package com.grand.uz.launcher.update;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Fixed-size replacements, applied in order to a staged copy. Never write into a running cache. */
final class CacheDelta {
    private static final String SUFFIX = ".guzdiff";
    static void expand(Path live, Path staged, List<Path> files, boolean patch) throws IOException {
        for (int index=0; index<files.size(); index++) {
            Path delta=files.get(index);
            String name=delta.toString().replace('\\','/');
            if (!name.endsWith(SUFFIX)) continue;
            String target=name.substring(0,name.length()-SUFFIX.length());
            if (!patch || !target.matches("texdb/(gta3/gta3|gta_int/gta_int|samp/samp)[.]dxt[.](dat|tmb)|texdb/(samp|gta3|gta_int)[.]img"))
                throw new IOException("Noto‘g‘ri kesh yangilanishi");
            Path relative=Paths.get(target), source=live.resolve(relative), dest=staged.resolve(relative);
            if (Files.exists(dest) || !Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Kesh fayli mos emas: "+target);
            MessageDigest digest;
            try { digest=MessageDigest.getInstance("SHA-256"); }
            catch (NoSuchAlgorithmException e) { throw new IOException(e); }
            byte[] expected=new byte[32], buffer=new byte[256*1024];
            try (DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(staged.resolve(delta))))) {
                if (in.readInt()!=0x47555A31) throw new IOException("Yangilanish formati xato");
                long length=in.readLong();
                int count=in.readInt();
                in.readFully(expected);
                if (length!=Files.size(source) || count<1 || count>50000)
                    throw new IOException("Kesh hajmi mos emas: "+target);
                if (length>staged.toFile().getUsableSpace()-32L*1024*1024)
                    throw new IOException("Telefonda bo‘sh joy yetarli emas");
                try (RandomAccessFile old=new RandomAccessFile(source.toFile(),"r");
                     OutputStream out=new DigestOutputStream(new BufferedOutputStream(Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)),digest)) {
                    long pos=0;
                    for (int k=0;k<=count;k++) {
                        long next=k==count?length:in.readLong();
                        int size=k==count?0:in.readInt();
                        if(next<pos || next>length || size<0 || size>length-next) throw new IOException("Kesh bo‘lagi xato");
                        while(pos<next) {
                            int n=(int)Math.min(next-pos,buffer.length);
                            old.readFully(buffer,0,n);out.write(buffer,0,n);pos+=n;
                        }
                        while(size>0) {
                            int n=Math.min(size,buffer.length);
                            in.readFully(buffer,0,n);out.write(buffer,0,n);pos+=n;size-=n;
                        }
                        old.seek(pos);
                    }
                }
                if(in.read()!=-1 || !MessageDigest.isEqual(expected,digest.digest()))
                    throw new IOException("Kesh fayli tekshiruvdan o‘tmadi: "+target);
            }
            Files.delete(staged.resolve(delta));
            files.set(index,relative);
        }
    }
}
