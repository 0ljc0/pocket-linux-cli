package com.pocketlinux.pocket_linux;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Only for the SHA-256 pinned Base archive. No owner changes or system tar. */
public final class UbuntuImage {
    public interface Fs {
        void chmod(File file,int mode) throws Exception;
        void link(String dest, File file) throws Exception;
        void progress(int n);
    }
    private static String field(byte[] b,int off,int len) {
        int j=off;
        while(j<off+len && b[j]!=0)j++;
        return new String(b,off,j-off,StandardCharsets.UTF_8);
    }
    private static int oct(byte[] b,int off,int len) {
        return Integer.parseInt(field(b,off,len).trim(),8);
    }
    private static void require(boolean b) throws IOException {
        if (!b) throw new IOException("Unexpected Ubuntu Base format");
    }
    public static void extract(File image, File dir, Fs fs) throws Exception {
        require(dir.isDirectory() && dir.list()!=null && dir.list().length==0);
        Map<File,String> links=new LinkedHashMap<>();
        List<File> directories=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        int count=0,percent=-1;
        long total=0;
        byte[] h=new byte[512], data=new byte[65536];
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(
              new GZIPInputStream(new FileInputStream(image),65536),65536))) {
            while(true){
                in.readFully(h);
                if(h[0]==0) break;
                int sum=0;
                for(int j=0;j<512;j++) sum+=j>=148 && j<156 ? 32 : h[j]&255;
                require(sum==oct(h,148,8));
                String path=field(h,0,100);
                int size=oct(h,124,12),mode=oct(h,100,8)&0777;
                require(size>=0 && size<=104728695);
                int type=h[156];
                if(type=='x') {
                    // All extended headers of this image record timestamps only.
                    require(size<=data.length);
                    in.readFully(data,0,size);
                    String ext=new String(data,0,size,StandardCharsets.UTF_8);
                    for(String e:ext.split("\n")) require(e.matches("[0-9]+ [acm]time=[0-9.]+"));
                } else {
                    if(path.endsWith("/")) path=path.substring(0,path.length()-1);
                    require(!path.isEmpty() && !path.startsWith("/") && !path.contains("//") &&
                      !Arrays.asList(path.split("/")).contains("..") && seen.add(path));
                    File f=new File(dir,path);
                    require(f.getParentFile().isDirectory());
                    if(type=='0' || type==0) {
                        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(f),32768)){
                            for(int left=size;left>0;){
                                int n=Math.min(left,data.length);
                                in.readFully(data,0,n);out.write(data,0,n);left-=n;
                            }
                        }
                        fs.chmod(f,mode);
                        total+=size;
                    } else if(type=='5'){
                        require(size==0 && f.mkdir()); directories.add(f);
                    } else if(type=='2'){
                        require(size==0);links.put(f,field(h,157,100));
                    } else throw new IOException("Unsupported entry");
                    ++count;
                    int next=count*100/3413;
                    if(next>=percent+3 && next<100) {fs.progress(next);percent=next;}
                }
                in.readFully(data,0,(512-size%512)%512);
            }
            require(count==3413 && links.size()==194 && directories.size()==655 && total==104728695L);
        }
        // File writes have finished, so no archive link can redirect a later write.
        for(Map.Entry<File,String> e:links.entrySet())fs.link(e.getValue(),e.getKey());
        for(File f:directories)fs.chmod(f,0755);
        fs.progress(100);
    }
}
