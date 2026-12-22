package tv.home;
import java.util.*;
import java.lang.ref.WeakReference;
final public class Fonts {
 static final byte[][] NONE=new byte[0][];
 private static WeakReference<Object> owner=new WeakReference<>(null);
 private static volatile byte[][] current=NONE;
 public static synchronized void release(Object source){
  if(owner.get()==source){owner.clear();current=NONE;}
 }
 public static synchronized byte[][] get(){return owner.get()==null?NONE:current;}
 public static synchronized void accept(Object source,byte[] block){
  owner=new WeakReference<>(source);
  current=NONE;
  try{current=extract(block);}catch(IllegalArgumentException ignored){}
 }
 static byte[][] extract(byte[] a){
  if(a.length>6291456)return NONE;
  ArrayList<byte[]> fonts=new ArrayList<>();
  scan(a,0,a.length,false,fonts);
  return fonts.toArray(NONE);
 }
 static int word(byte[] a,int p){
  return ((a[p]&255)<<24)|((a[p+1]&255)<<16)|((a[p+2]&255)<<8)|(a[p+3]&255);
 }
 static void scan(byte[] a,int p,int end,boolean inner,List<byte[]> result){
  while(p<end&&result.size()<12){
   int b=a[p]&255,n=Integer.numberOfLeadingZeros(b)-23;
   if(n>4||p+n>=end)throw new IllegalArgumentException();
   int tag=0;
   while(n-->0)tag=(tag<<8)|(a[p++]&255);
   b=a[p++]&255;n=Integer.numberOfLeadingZeros(b)-23;
   if(n>8||p+n-1>end)throw new IllegalArgumentException();
   long len=b&(255>>n);
   while(--n>0)len=(len<<8)|(a[p++]&255);
   if(len>end-p)throw new IllegalArgumentException();
   int next=p+(int)len;
   if(!inner&&tag==0x61a7)scan(a,p,next,true,result);
   if(inner&&tag==0x465c&&len>=12&&len<=4194304){
    int magic=word(a,p),count=((a[p+4]&255)<<8)|(a[p+5]&255);
    if((magic==0x10000||magic==0x4f54544f)&&count>0&&12+16*count<=len){
     boolean ok=true;
     for(int i=0;i<count;i++){
      int off=word(a,p+20+i*16),size=word(a,p+24+i*16);
      if(off<0||size<0||off>len-size){ok=false;break;}
     }
     if(ok)result.add(Arrays.copyOfRange(a,p,next));
    }
   }
   p=next;
  }
 }
}
