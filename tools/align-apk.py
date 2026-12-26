#!/usr/bin/env python3
"""Repack the launcher APK: replace classes.dex with a new dex, drop old signatures and keep every STORED entry
aligned the way zipalign does:
  resources.arsc  4-byte boundary   (Android R+ refuses to install it otherwise: "-124 ... resources.arsc ... stored
                                     uncompressed and aligned on a 4-byte boundary")
  *.so            4096-byte boundary (when stored)
  others          4-byte boundary
DEFLATED entries need no alignment. The padding is a ZIP extra field (id 0xD935) in the local header only.
usage: align-apk.py <base.apk> <classes.dex> <out.apk>
"""
import sys, os, struct, zlib, binascii, zipfile


def main():
    src, dexpath, outpath = sys.argv[1:4]
    dex = open(dexpath, 'rb').read()
    z = zipfile.ZipFile(src)
    entries = []
    for info in z.infolist():
        name = info.filename
        if name.startswith('META-INF/') and name.upper().endswith(('.SF', '.RSA', '.DSA', '.EC', '.MF')):
            continue
        data = dex if name == 'classes.dex' else z.read(name)
        entries.append((name, info, data))
    comment = z.comment or b''

    out = open(outpath, 'wb')
    offset = 0
    central = []
    for name, info, data in entries:
        nb = name.encode('utf-8')
        flags = 0x0800 if any(b > 127 for b in nb) else 0
        y, mo, d, h, mi, s = info.date_time
        dtime = ((h << 11) | (mi << 5) | (s // 2)) & 0xFFFF
        ddate = (((max(y, 1980) - 1980) << 9) | (mo << 5) | d) & 0xFFFF
        isdir = name.endswith('/')
        method = 0 if isdir else info.compress_type
        if isdir:
            crc = 0
            usize = 0
            comp = b''
        else:
            crc = binascii.crc32(data) & 0xFFFFFFFF
            usize = len(data)
            if method == 8:
                co = zlib.compressobj(9, zlib.DEFLATED, -15)
                comp = co.compress(data) + co.flush()
            else:
                comp = data
        csize = len(comp)
        extra = b''
        if method == 0 and not isdir:
            align = 4096 if name.endswith('.so') else 4
            base = offset + 30 + len(nb)
            pad = (align - (base % align)) % align
            if pad:
                if pad < 4:
                    pad += align
                extra = struct.pack('<HH', 0xD935, pad - 4) + b'\x00' * (pad - 4)
            assert (offset + 30 + len(nb) + len(extra)) % align == 0
        lh = struct.pack('<IHHHHHIIIHH', 0x04034b50, 20, flags, method, dtime, ddate, crc, csize, usize, len(nb), len(extra))
        out.write(lh)
        out.write(nb)
        out.write(extra)
        out.write(comp)
        ch = struct.pack('<IHHHHHHIIIHHHHHII', 0x02014b50, 20, 20, flags, method, dtime, ddate, crc, csize, usize,
                         len(nb), 0, 0, 0, 0, info.external_attr & 0xFFFFFFFF, offset)
        central.append((ch, nb))
        offset += 30 + len(nb) + len(extra) + len(comp)

    cd_offset = offset
    for ch, nb in central:
        out.write(ch)
        out.write(nb)
    cd_size = out.tell() - cd_offset
    out.write(struct.pack('<IHHHHIIH', 0x06054b50, 0, 0, len(central), len(central), cd_size, cd_offset, len(comment)))
    out.write(comment)
    out.close()

    # verify: zip opens, arsc stored & 4-byte aligned, sizes match
    zz = zipfile.ZipFile(outpath)
    bad = zz.testzip()
    f = open(outpath, 'rb')
    for i in zz.infolist():
        if i.filename in ('resources.arsc',):
            f.seek(i.header_offset + 26)
            nlen, elen = struct.unpack('<HH', f.read(4))
            off = i.header_offset + 30 + nlen + elen
            print('resources.arsc method', i.compress_type, 'data offset', off, 'aligned4', off % 4 == 0)
    f.close()
    print('wrote', outpath, os.path.getsize(outpath), 'entries', len(zz.infolist()), 'bad', bad)


if __name__ == '__main__':
    main()
