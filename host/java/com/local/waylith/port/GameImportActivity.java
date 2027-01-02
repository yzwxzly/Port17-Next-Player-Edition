package com.local.waylith.port;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ContentResolver;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Imports (or re-imports) the player's own RimWorld copy while staying in the launcher: it shows only the picker and
 * progress dialogs, copies the chosen zip/folder into files/import, finds the game inside it and runs SetupService. It
 * never starts the game's native activity. ReimportActivity starts this with reimport=true after putting
 * game/port-setup.txt aside; on success SetupService writes a new port-setup.txt and saves/mods are kept as before.
 */
public final class GameImportActivity extends Activity
{
    static volatile boolean imported;
    private static final int REQ_ZIP = 9001;
    private static final int REQ_FOLDER = 9002;

    private File ext;
    private File into;
    private ProgressDialog pd;
    private boolean reimport;
    private boolean attempted;
    private boolean succeeded;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        ext = getExternalFilesDir(null);
        if (ext == null)
        {
            finish();
            return;
        }
        reimport = getIntent() != null && getIntent().getBooleanExtra("reimport", false);
        if (savedInstanceState == null)
        {
            showChoice(null);
        }
    }

    private void showChoice(final String problem)
    {
        StringBuilder text = new StringBuilder();
        if (reimport)
        {
            text.append("重新导入游戏：存档、设置和 mod 都会保留，只替换游戏本体。\n\n");
        }
        text.append("这个启动包只包含手机移植部分，不含游戏本体。请导入你自己的 RimWorld 1.7：\n\n")
            .append("1. 在电脑的 Steam 库里右键 RimWorld → 管理 → 浏览本地文件，打开游戏文件夹；\n")
            .append("2. 把整个文件夹打包成 zip 传到手机上（或直接把整个文件夹拷到手机上）；\n")
            .append("3. 点下面的按钮选择它。\n\n")
            .append("需要约 3 GB 空闲空间，复制和处理需要一两分钟。\n\n")
            .append("本程序是 RimWorld 的非官方安卓移植，免费提供，与 Ludeon Studios 无关。\n");
        if (problem != null && problem.length() > 0)
        {
            text.append("\n上次没有成功：").append(problem).append("\n");
        }
        new AlertDialog.Builder(this)
            .setTitle(reimport ? "重新导入游戏（启动器内完成）" : "导入游戏（启动器内完成）")
            .setMessage(text.toString())
            .setCancelable(false)
            .setPositiveButton("选择压缩包", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    pick(false);
                }
            })
            .setNeutralButton("选择文件夹", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    pick(true);
                }
            })
            .setNegativeButton("取消", new DialogInterface.OnClickListener()
            {
                @Override
                public void onClick(DialogInterface d, int which)
                {
                    cancelImport();
                }
            })
            .show();
    }

    private void pick(boolean folder)
    {
        try
        {
            Intent intent;
            if (folder)
            {
                intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            }
            else
            {
                intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
            }
            startActivityForResult(intent, folder ? REQ_FOLDER : REQ_ZIP);
        }
        catch (Throwable e)
        {
            showChoice("打不开文件选择器：" + e);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data)
    {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null)
        {
            showChoice(null);
            return;
        }
        final Uri uri = data.getData();
        final boolean folder = requestCode == REQ_FOLDER;
        if (ext.getUsableSpace() < (3L << 30))
        {
            showChoice("手机上的空闲空间不够（需要约 3 GB，现在只有 " + (ext.getUsableSpace() >> 20) + " MB）。");
            return;
        }
        attempted = true;
        pd = new ProgressDialog(this);
        pd.setMessage("正在复制游戏文件…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                try
                {
                    into = new File(ext, "import");
                    deleteTree(into);
                    into.mkdirs();
                    File folderOut = new File(into, "imported");
                    folderOut.mkdirs();
                    if (folder)
                    {
                        String id = DocumentsContract.getTreeDocumentId(uri);
                        copyTree(uri, id, folderOut);
                    }
                    else
                    {
                        copyZip(uri, folderOut);
                    }
                    final File root = findGame(into, 4);
                    if (root == null)
                    {
                        ui.post(new Runnable()
                        {
                            @Override
                            public void run()
                            {
                                hideProgress();
                                showChoice("所选文件里没有找到 RimWorld 游戏文件（应包含 Version.txt、Assembly-CSharp.dll、Data 文件夹）。请选择 Steam 里 RimWorld 的整个游戏文件夹或它的压缩包。");
                            }
                        });
                        return;
                    }
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            runSetup(root);
                        }
                    });
                }
                catch (final Throwable e)
                {
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            hideProgress();
                            showChoice("复制失败：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
                        }
                    });
                }
            }
        }, "PortGameImport").start();
    }

    private void runSetup(final File root)
    {
        if (pd != null)
        {
            pd.setMessage("正在处理游戏文件…");
        }
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                String state = "error";
                String message = "";
                final File resultFile = new File(ext, "setup/result.txt");
                final File progressFile = new File(ext, "setup/progress.txt");
                try
                {
                    resultFile.delete();
                    progressFile.delete();
                    Intent svc = new Intent(GameImportActivity.this, SetupService.class);
                    svc.putExtra("root", root.getPath());
                    svc.putExtra("safe", false);
                    startService(svc);
                    long started = System.currentTimeMillis();
                    long goneSince = 0;
                    while (!resultFile.exists())
                    {
                        Thread.sleep(500);
                        String step = readText(progressFile);
                        if (step.length() > 0)
                        {
                            final String shown = step;
                            ui.post(new Runnable()
                            {
                                @Override
                                public void run()
                                {
                                    if (pd != null && pd.isShowing())
                                    {
                                        pd.setMessage("正在处理游戏文件：" + shown + "\n\n请停留在这个界面，不要切出去或划掉本应用。");
                                    }
                                }
                            });
                        }
                        if (System.currentTimeMillis() - started > 5000 && !setupRunning())
                        {
                            if (goneSince == 0)
                            {
                                goneSince = System.currentTimeMillis();
                            }
                            else if (System.currentTimeMillis() - goneSince > 3000 && !resultFile.exists())
                            {
                                break;
                            }
                        }
                        else
                        {
                            goneSince = 0;
                        }
                    }
                    if (resultFile.exists())
                    {
                        String text = readText(resultFile);
                        int nl = text.indexOf('\n');
                        state = nl < 0 ? text.trim() : text.substring(0, nl).trim();
                        message = nl < 0 ? "" : text.substring(nl + 1).trim();
                    }
                    else
                    {
                        message = "处理程序意外退出了。";
                    }
                }
                catch (Throwable e)
                {
                    message = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String st = state;
                final String msg = message;
                ui.post(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        hideProgress();
                        if ("ok".equals(st) && new File(ext, "game/port-setup.txt").isFile())
                        {
                            succeeded = true;
                            try
                            {
                                new File(ext, ReimportActivity.ASIDE).delete();
                            }
                            catch (Throwable ignored)
                            {
                            }
                            new AlertDialog.Builder(GameImportActivity.this)
                                .setTitle("游戏文件已准备好")
                                .setMessage("新版本已经导入完成，存档、设置和 mod 已保留。" + (msg.length() == 0 ? "" : "\n" + msg))
                                .setPositiveButton("好", new DialogInterface.OnClickListener()
                                {
                                    @Override
                                    public void onClick(DialogInterface d, int which)
                                    {
                                        imported = true;
                                        try
                                        {
                                            deleteTree(into);
                                        }
                                        catch (Throwable ignored)
                                        {
                                        }
                                        setResult(RESULT_OK);
                                        finish();
                                    }
                                })
                                .setCancelable(false)
                                .show();
                        }
                        else
                        {
                            showChoice(msg);
                        }
                    }
                });
            }
        }, "PortGameSetup").start();
    }

    private boolean setupRunning()
    {
        try
        {
            android.app.ActivityManager manager = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            java.util.List<android.app.ActivityManager.RunningAppProcessInfo> processes = manager == null ? null : manager.getRunningAppProcesses();
            if (processes != null)
            {
                for (int i = 0; i < processes.size(); i++)
                {
                    if (processes.get(i).processName.endsWith(":setup"))
                    {
                        return true;
                    }
                }
            }
        }
        catch (Throwable ignored)
        {
        }
        return false;
    }

    private void hideProgress()
    {
        try
        {
            if (pd != null)
            {
                pd.dismiss();
            }
        }
        catch (Throwable ignored)
        {
        }
        pd = null;
    }

    private void cancelImport()
    {
        try
        {
            if (reimport && !succeeded)
            {
                File aside = new File(ext, ReimportActivity.ASIDE);
                if (aside.exists())
                {
                    aside.renameTo(new File(ext, "game/port-setup.txt"));
                }
            }
            if (!succeeded && into != null)
            {
                deleteTree(into);
            }
        }
        catch (Throwable ignored)
        {
        }
        finish();
    }

    @Override
    public void onBackPressed()
    {
        cancelImport();
    }

    private void copyZip(Uri uri, File out) throws IOException
    {
        InputStream raw = getContentResolver().openInputStream(uri);
        if (raw == null)
        {
            throw new IOException("无法打开所选文件");
        }
        ZipInputStream in = new ZipInputStream(raw);
        try
        {
            ZipEntry e;
            int n = 0;
            while ((e = in.getNextEntry()) != null)
            {
                String name = e.getName().replace('\\', '/');
                if (name.startsWith("/") || name.contains("../"))
                {
                    continue;
                }
                File dst = new File(out, name);
                if (e.isDirectory() || name.endsWith("/"))
                {
                    dst.mkdirs();
                    continue;
                }
                File par = dst.getParentFile();
                if (par != null)
                {
                    par.mkdirs();
                }
                OutputStream os = new FileOutputStream(dst);
                try
                {
                    byte[] buf = new byte[16384];
                    int r;
                    while ((r = in.read(buf)) > 0)
                    {
                        os.write(buf, 0, r);
                    }
                }
                finally
                {
                    os.close();
                }
                n++;
                if (n % 200 == 0 && pd != null)
                {
                    final int count = n;
                    ui.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            if (pd != null && pd.isShowing())
                            {
                                pd.setMessage("正在解压游戏文件… " + count + " 个");
                            }
                        }
                    });
                }
            }
            if (n == 0)
            {
                throw new IOException("压缩包是空的或不是 zip 格式");
            }
        }
        finally
        {
            in.close();
        }
    }

    private void copyTree(Uri tree, String docId, File out) throws IOException
    {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        ContentResolver cr = getContentResolver();
        Cursor c = cr.query(children, new String[] {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE }, null, null, null);
        if (c == null)
        {
            throw new IOException("读不到所选文件夹");
        }
        try
        {
            while (c.moveToNext())
            {
                String id = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (name == null || name.length() == 0)
                {
                    continue;
                }
                File dst = new File(out, name);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime))
                {
                    dst.mkdirs();
                    copyTree(tree, id, dst);
                }
                else
                {
                    File par = dst.getParentFile();
                    if (par != null)
                    {
                        par.mkdirs();
                    }
                    InputStream in = cr.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id));
                    if (in == null)
                    {
                        continue;
                    }
                    OutputStream os = new FileOutputStream(dst);
                    try
                    {
                        byte[] buf = new byte[16384];
                        int r;
                        while ((r = in.read(buf)) > 0)
                        {
                            os.write(buf, 0, r);
                        }
                    }
                    finally
                    {
                        os.close();
                        in.close();
                    }
                }
            }
        }
        finally
        {
            c.close();
        }
    }

    private static File findGame(File dir, int depth)
    {
        if (new File(dir, "Version.txt").isFile() && new File(dir, "Assembly-CSharp.dll").isFile())
        {
            return dir;
        }
        File[] inside = depth > 0 ? dir.listFiles() : null;
        if (inside != null)
        {
            for (int i = 0; i < inside.length; i++)
            {
                if (inside[i].isDirectory())
                {
                    File found = findGame(inside[i], depth - 1);
                    if (found != null)
                    {
                        return found;
                    }
                }
            }
        }
        return null;
    }

    private static void deleteTree(File dir)
    {
        if (dir == null)
        {
            return;
        }
        File[] fs = dir.listFiles();
        if (fs != null)
        {
            for (int i = 0; i < fs.length; i++)
            {
                if (fs[i].isDirectory())
                {
                    deleteTree(fs[i]);
                }
                else
                {
                    fs[i].delete();
                }
            }
        }
        dir.delete();
    }

    private static String readText(File file)
    {
        try
        {
            InputStream in = new FileInputStream(file);
            try
            {
                byte[] buf = new byte[(int) Math.min(Math.max(file.length(), 1), 1 << 16)];
                int n = in.read(buf);
                return n > 0 ? new String(buf, 0, n, "UTF-8") : "";
            }
            finally
            {
                in.close();
            }
        }
        catch (IOException none)
        {
            return "";
        }
    }
}
