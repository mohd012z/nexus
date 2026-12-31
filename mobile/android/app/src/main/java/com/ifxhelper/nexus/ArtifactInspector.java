package com.ifxhelper.nexus;

import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;

/** Read-only artifact triage; never executes or extracts archive entries. */
final class ArtifactInspector {
    static String format(byte[] h) {
        if(h.length>=4 && h[0]==127 && h[1]=='E' && h[2]=='L' && h[3]=='F') return "ELF";
        if(h.length>=4 && h[0]=='d' && h[1]=='e' && h[2]=='x' && h[3]==10) return "DEX";
        if(h.length>=4 && h[0]=='G' && h[1]=='G' && h[2]=='U' && h[3]=='F') return "GGUF";
        if(h.length>=4 && h[0]=='P' && h[1]=='K' && ((h[2]==3&&h[3]==4)||(h[2]==5&&h[3]==6))) return "ZIP";
        if(h.length>=2 && h[0]=='M' && h[1]=='Z') return "MZ (PE candidate)";
        if(h.length>=8 && (h[0]&255)==137 && h[1]=='P' && h[2]=='N' && h[3]=='G' && h[4]==13 && h[5]==10 && h[6]==26 && h[7]==10) return "PNG";
        if(h.length>=3 && (h[0]&255)==255 && (h[1]&255)==216 && (h[2]&255)==255) return "JPEG";
        if(h.length>=12 && h[0]=='R' && h[1]=='I' && h[2]=='F' && h[3]=='F' && h[8]=='W' && h[9]=='E' && h[10]=='B' && h[11]=='P') return "WebP";
        if(h.length>=5 && h[0]=='%' && h[1]=='P' && h[2]=='D' && h[3]=='F' && h[4]=='-') return "PDF";
        return "Unknown";
    }
    static String inspect(InputStream source, java.util.function.BooleanSupplier cancelled) throws Exception {
        if(source==null) throw new IOException("File unavailable");
        try(BufferedInputStream in=new BufferedInputStream(source)){
            in.mark(64);byte[] header=in.readNBytes(64);in.reset();
            String kind=format(header);MessageDigest sha=MessageDigest.getInstance("SHA-256");
            byte[] buf=new byte[65536];long size=0;int n;
            while((n=in.read(buf))!=-1){if(cancelled.getAsBoolean())throw new IOException("Cancelled");sha.update(buf,0,n);size+=n;}
            StringBuilder hex=new StringBuilder();for(byte b:sha.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
            StringBuilder report=new StringBuilder("READ-ONLY ARTIFACT TRIAGE\nFormat: "+kind+"\nBytes: "+size+"\nSHA-256: "+hex);
            if(kind.equals("ELF")&&header.length>=20){int endian=header[5]&255;int machine=endian==1?(header[18]&255)|((header[19]&255)<<8):((header[18]&255)<<8)|(header[19]&255);report.append("\nELF class: ").append(header[4]&255).append("\nMachine ID: ").append(machine);}
            if(kind.equals("DEX")&&header.length>=64){java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN);report.append("\nDEX declared file bytes: ").append(Integer.toUnsignedLong(b.getInt(32))).append("\nDEX header bytes: ").append(Integer.toUnsignedLong(b.getInt(36))).append("\nDEX endian tag: ").append(Integer.toHexString(b.getInt(40))).append("\nDEX declared string count: ").append(Integer.toUnsignedLong(b.getInt(56)));}
            report.append("\nScope: header metadata and full-file hash only; no decompilation or execution.");
            return report.toString();
        }
    }
}
