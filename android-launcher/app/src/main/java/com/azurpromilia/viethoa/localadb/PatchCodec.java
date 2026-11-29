package com.azurpromilia.viethoa.localadb;
import java.io.*;
import java.util.zip.GZIPInputStream;

/** Bounded, reversible XOR. Streaming keeps the 132 MB language pool out of the Java heap. */
final class PatchCodec {
 static void apply(InputStream basis,InputStream compressed,OutputStream out,long basisSize,long outputSize)throws IOException{
  if(basisSize<0||outputSize<0||Math.max(basisSize,outputSize)>536870912L)throw new StellaException("E-DATA-SCHEMA","Kích thước payload không hợp lệ.",null);
  try(GZIPInputStream diff=new GZIPInputStream(compressed,131072)){
   byte[] a=new byte[131072],b=new byte[131072];long position=0,total=Math.max(basisSize,outputSize);
   while(position<total){int n=(int)Math.min(a.length,total-position);java.util.Arrays.fill(a,0,n,(byte)0);int take=(int)Math.max(0,Math.min(n,basisSize-position));readExact(basis,a,take);readExact(diff,b,n);for(int i=0;i<n;i++)a[i]^=b[i];int emit=(int)Math.max(0,Math.min(n,outputSize-position));out.write(a,0,emit);position+=n;}
   if(diff.read()!=-1||basis.read()!=-1)throw new StellaException("E-DATA-UNVERIFIED","Payload hoặc tệp nguồn có dữ liệu thừa.",null);
  }
 }
 private static void readExact(InputStream in,byte[] b,int n)throws IOException{int p=0;while(p<n){int k=in.read(b,p,n-p);if(k<0)throw new StellaException("E-DATA-UNVERIFIED","Payload hoặc tệp nguồn bị thiếu.",null);if(k==0)continue;p+=k;}}
}
