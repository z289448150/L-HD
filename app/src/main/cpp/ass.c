#include <jni.h>
#include <ass/ass.h>
#include <stdlib.h>
#include <stdint.h>
#include <string.h>
static ASS_Library *lib;
static ASS_Renderer *renderer;
static ASS_Track *track;
#define API(t) JNIEXPORT t JNICALL
API(void) Java_tv_home_AssLayer_close(JNIEnv* e,jclass c){
 if(track)ass_free_track(track);
 if(renderer)ass_renderer_done(renderer);
 if(lib)ass_library_done(lib);
 track=NULL; renderer=NULL; lib=NULL;
}
static char* copy(JNIEnv* e,jbyteArray a){
 int n=(*e)->GetArrayLength(e,a);
 if(n<=0||n>4194304)return NULL;
 char *s=calloc(1,n+1);
 if(s)(*e)->GetByteArrayRegion(e,a,0,n,(jbyte*)s);
 return s;
}
API(jboolean) Java_tv_home_AssLayer_start(JNIEnv* e,jclass c,jbyteArray data,jstring font,jboolean embedded){
 if(!lib)lib=ass_library_init();
 if(!lib)return 0;
 if(!renderer){
  renderer=ass_renderer_init(lib);
  if(!renderer)return 0;
  const char *path=(*e)->GetStringUTFChars(e,font,NULL);
  if(!path)return 0;
  ass_set_fonts(renderer,path,"sans-serif",ASS_FONTPROVIDER_AUTODETECT,NULL,1);
  (*e)->ReleaseStringUTFChars(e,font,path);
  ass_set_cache_limits(renderer,256,12);
 }
 if(track)ass_free_track(track);
 track=NULL;
 char *s=copy(e,data);
 if(!s)return 0;
 if(embedded){
  track=ass_new_track(lib);
  if(track)ass_process_codec_private(track,s,strlen(s));
 }else track=ass_read_memory(lib,s,strlen(s),NULL);
 free(s);
 return track && (embedded ? track->event_format!=NULL : track->n_events>0);
}
API(void) Java_tv_home_AssLayer_size(JNIEnv* e,jclass c,jint w,jint h,jdouble scale){
 if(!renderer)return;
 ass_set_frame_size(renderer,w,h);
 ass_set_font_scale(renderer,scale);
}
API(jintArray) Java_tv_home_AssLayer_frame(JNIEnv* e,jclass c,jint ms,jint w,jint h){
 if(!track||!renderer||w<1||h<1||w>1920||h>1080)return NULL;
 int changed=0,x=w,y=h,r=0,b=0;
 ASS_Image *head=ass_render_frame(renderer,track,ms,&changed);
 if(!changed)return NULL;
 for(ASS_Image *i=head;i;i=i->next){
  if(i->w<=0||i->h<=0)continue;
  if(i->dst_x<0||i->dst_y<0||i->dst_x>w-i->w||i->dst_y>h-i->h)return NULL;
  if(i->dst_x<x)x=i->dst_x;
  if(i->dst_y<y)y=i->dst_y;
  if(i->dst_x+i->w>r)r=i->dst_x+i->w;
  if(i->dst_y+i->h>b)b=i->dst_y+i->h;
 }
 if(r<=x||b<=y)return (*e)->NewIntArray(e,0);
 int stride=r-x,n=4+stride*(b-y);
 uint32_t *p=calloc(n,4);if(!p)return NULL;
 p[0]=x;p[1]=y;p[2]=stride;p[3]=b-y;
 for(ASS_Image *i=head;i;i=i->next){
  unsigned color=i->color;
  for(int row=0;row<i->h;row++)for(int col=0;col<i->w;col++){
   unsigned a=i->bitmap[row*i->stride+col]*(255-(color&255))/255;
   if(!a)continue;
   uint32_t *dst=p+4+(i->dst_y-y+row)*stride+i->dst_x-x+col;
   unsigned old=(*dst>>24)*(255-a)/255,alpha=a+old,v=alpha<<24;
   for(int k=0;k<=16;k+=8)v|=((((color>>(k+8))&255)*a+((*dst>>k)&255)*old)/alpha)<<k;
   *dst=v;
  }
 }
 jintArray result=(*e)->NewIntArray(e,n);
 if(result)(*e)->SetIntArrayRegion(e,result,0,n,(jint*)p);
 free(p);return result;
}
API(void) Java_tv_home_AssLayer_font(JNIEnv* e,jclass c,jbyteArray data,jint index){
 if(!lib)lib=ass_library_init();
 if(!lib)return;
 int n=(*e)->GetArrayLength(e,data);
 if(n<12||n>4194304||index<0||index>=12)return;
 char name[]="fontA.ttf";name[4]+=index;
 jbyte *buf=(*e)->GetByteArrayElements(e,data,NULL);
 if(!buf)return;
 ass_add_font(lib,name,(char*)buf,n);
 (*e)->ReleaseByteArrayElements(e,data,buf,JNI_ABORT);
}
API(jboolean) Java_tv_home_AssLayer_add(JNIEnv* e,jclass c,jbyteArray line,jint age,jint duration){
 if(!track||age<0||age>=duration)return 0;
 char *s=copy(e,line);if(!s)return 0;
 int before=track->n_events;
 ass_process_chunk(track,s,strlen(s),-age,duration);free(s);
 return track->n_events==before+1;
}

