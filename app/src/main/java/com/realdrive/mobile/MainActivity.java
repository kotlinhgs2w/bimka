package com.realdrive.mobile;
import android.app.Activity;
import android.os.Bundle;
import android.opengl.*;
import android.graphics.*;
import android.view.*;
import java.util.ArrayList;
import java.nio.*;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;

public class MainActivity extends Activity implements GLSurfaceView.Renderer {
 GLSurfaceView gl; Hud hud;
 static final String[] names={"AERO GT","METRO S","DUNE 4X4","BOLT RS","HAULER"};
 static final int[] colors={0xff532a,0x3ce2d5,0xffbc28,0x8668ff,0xd73040};
 static final float[] power={11,8,7,14,6}, top={58,43,40,68,36}, turn={1.7f,2,1.45f,1.8f,1.25f};
 volatile int keys,cam,car,speed,damage;
 volatile boolean paused=true,reset,detail=true;
 float x,z=60,y,a,v,vy,steer,pitch,crush,hit;
 long last;
 Mesh world,scenery,shadow;
 Mesh[] cars=new Mesh[5];
 ArrayList<float[]> walls=new ArrayList<float[]>();
 protected void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(1152);
  getWindow().getDecorView().setSystemUiVisibility(5894);
  gl=new GLSurfaceView(this); gl.setRenderer(this);
  setContentView(gl);
  hud=new Hud(); addContentView(hud,new ViewGroup.LayoutParams(-1,-1));
 }
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)getWindow().getDecorView().setSystemUiVisibility(5894);}
 protected void onPause(){paused=true;keys=0;gl.onPause();super.onPause();}
 protected void onResume(){super.onResume();gl.onResume();}
 public void onBackPressed(){if(paused)finish();else paused=true;}
 static float sin(float r){return (float)Math.sin(r);}
 static float cos(float r){return (float)Math.cos(r);}
 static float clamp(float v,float l,float h){return Math.max(l,Math.min(v,h));}
 static class Mesh {
  FloatBuffer buf;
  Mesh(int n){buf=ByteBuffer.allocateDirect(n*28).order(ByteOrder.nativeOrder()).asFloatBuffer();}
  void point(float x,float y,float z,int c,float b){
   buf.put(x).put(y).put(z).put(((c>>16)&255)*b/255).put(((c>>8)&255)*b/255).put((c&255)*b/255).put(1);
  }
  void quad(int c,float b,float... p){
   for(int i:new int[]{0,3,6,0,6,9})point(p[i],p[i+1],p[i+2],c,b);
  }
  void road(float x,float y,float z,float w,float d,int c){
   quad(c,1,x-w,y,z-d,x+w,y,z-d,x+w,y,z+d,x-w,y,z+d);
  }
  void box(float x,float y,float z,float w,float h,float d,int c){
   float l=x-w,r=x+w,f=z-d,t=z+d,u=y+h;
   road(x,u,z,w,d,c);
   quad(c,.84f,l,y,t,r,y,t,r,u,t,l,u,t);
   quad(c,.72f,l,y,f,r,y,f,r,u,f,l,u,f);
   quad(c,.66f,l,y,t,l,y,f,l,u,f,l,u,t);
   quad(c,.93f,r,y,t,r,y,f,r,u,f,r,u,t);
   road(x,y,z,w,d,0x292c34);
  }
  void draw(GL10 g){
   int n=buf.limit()/7;
   buf.position(0);g.glVertexPointer(3,GL10.GL_FLOAT,28,buf);
   buf.position(3);g.glColorPointer(4,GL10.GL_FLOAT,28,buf);
   g.glDrawArrays(GL10.GL_TRIANGLES,0,n);
  }
  Mesh done(){buf.flip();return this;}
 }
 void block(float x,float z,float w,float h,float d,int c){
  world.box(x,0,z,w,h,d,c);
  walls.add(new float[]{x,z,w,d,h});
 }
 void build(){
  world=new Mesh(46000);
  scenery=new Mesh(43000);
  shadow=new Mesh(12);shadow.road(0,0,0,1.14f,2.18f,0x353b46);shadow.done();
  walls.clear();
  for(int i=-345;i<360;i+=30)for(int j=-345;j<360;j+=30)
   world.road(i,-.04f,j,15,15,0x91b782);
  for(int i=-120;i<=120;i+=60){
   for(int j=-125;j<130;j+=10){
    world.road(i,0,j,9,5,0x505664);
    world.road(j,.01f,i,5,9,0x505664);
   }
   for(int j=-126;j<127;j+=6){
    if(Math.abs(j%60)<10||Math.abs(j%60)>50)continue;
    world.road(i,.03f,j,.1f,1.5f,0xf6d783);
    world.road(j,.03f,i,1.5f,.1f,0xf6d783);
   }
  }
  for(int i=-90;i<=90;i+=60)for(int j=-90;j<=90;j+=60){
   if(i>0&&j>0)continue;
   world.road(i,.02f,j,21,21,0xc0c6c7);
   for(int k=-1;k<=1;k+=2)for(int m=-1;m<=1;m+=2){
    int h=6+Math.abs(i*11+j*5+k*8+m*3)%23;
    int bx=i+k*10,bz=j+m*10;
    block(bx,bz,8,h,8,(k==m?0xa5bed0:0xe9d2bc));
    for(int q=2;q<h-1;q+=3)scenery.box(bx,q,bz,8.05f,1.4f,8.05f,0x48677f);
   }
  }
  for(int s=-1;s<=1;s+=2){
   block(s*132,0,1,1,133,0xe66b43);block(0,s*132,133,1,1,0xe66b43);
  }
  for(int i=0;i<6;i++)block(53+i%2*14,8+i*17,3,1.5f,1,0xf86b39);
  for(int i=0;i<3;i++){
   float b=i*30,f=18-i*21;
   world.quad(0xe66529,1,b-5,0,f+16,b+5,0,f+16,b+5,5,f,b-5,5,f);
   for(int k=-1;k<=1;k+=2){
    float e=b+5*k;
    world.quad(0x96402b,1,e,0,f+16,e,0,f,e,5,f,e,5,f);
   }
   world.quad(0xb75630,1,b-5,0,f,b+5,0,f,b+5,5,f,b-5,5,f);
  }
  for(int i=0;i<36;i++){
   float t=i*.174533f,b=220*sin(t),d=220*cos(t),h=30+(i*19)%53;
   for(int s=-1;s<=1;s+=2){
    scenery.quad(0x597c81,.95f,b-48,0,d+s*40,b+48,0,d+s*40,b,h,d,b,h,d);
    scenery.quad(0x496975,1,b+s*48,0,d-40,b+s*48,0,d+40,b,h,d,b,h,d);
   }
  }
  for(int i=14;i<50;i++)for(int j=71;j<109;j++){
   world.quad(0x9ebd66,.95f-.04f*((i+j)%2),
      i,hill(i,j),j,i+1,hill(i+1,j),j,i+1,hill(i+1,j+1),j+1,i,hill(i,j+1),j+1);
  }
  // Candy-stripe kerbs mark the outer loop. Garage quality toggles this batch.
  for(int s=-1;s<=1;s+=2)for(int j=-127;j<128;j+=2){
   scenery.road(j,.05f,128*s,.99f,.56f,(j+127)%4==0?0xf9efe1:0xef5230);
   scenery.road(128*s,.05f,j,.56f,.99f,(j+127)%4==0?0xf9efe1:0xef5230);
  }
  for(int i=0;i<3;i++){
   float b=i*30,f=18-i*21;
   for(int j=0;j<3;j++)for(int s=-1;s<=1;s+=2){
    float q=f+3+j*4,l=5.035f-.3125f*(q-f);
    scenery.quad(0xffdd85,1,b,l,q,b+s*3.4f,l-.625f,q+2,b+s*3.4f,l-.9375f,q+3,b,l-.3125f,q+1);
   }
  }
  scenery.done();
  world.done();
  for(int i=0;i<5;i++){
   Mesh m=new Mesh(3500);
   int c=colors[i],black=0x171d28;
   float w=i==1?.84f:1,d=i==1?1.69f:i==4?2.65f:2.16f;
   float h=i==2||i==4?1.23f:i==3?.78f:.94f;
   m.box(0,.24f,0,w,.2f,d,black);
   m.box(0,.42f,0,w,h-.42f,d,c);
   float cab=i==4?-.85f:.23f,len=i==2||i==1?d*.72f:d*.49f;
   m.box(0,h,cab,w*.88f,h*.52f,len,0x203846);
   m.box(0,h*1.52f,cab,w*.89f,.08f,len*.95f,c);
   m.box(0,h,cab,w*.9f,h*.55f,.06f,black);
   m.box(0,h-.28f,d,.98f*w,.23f,.025f,black);
   m.box(0,.48f,d,.26f,.13f,.05f,0xf1efd9);
   if(i==0||i==3)m.box(0,h+.16f,d-.1f,1.07f,.09f,.18f,black);
   if(i==4)m.box(0,h,1.23f,.84f,.04f,1.19f,black);
   for(int k=-1;k<=1;k+=2){
    m.box(k*w*.66f,h-.24f,d,.24f,.13f,.055f,0xff2432);
    m.box(k*w*.68f,h-.18f,-d,.23f,.14f,.04f,0xfffaca);
    m.box(k*w,h,-.6f,.14f,.11f,.1f,c);
    if(i==0||i==3)m.box(k*.75f,h,d-.1f,.04f,.17f,.08f,black);
    for(int j=-1;j<=1;j+=2){
     float r=h*.4f;
     for(int q=0;q<12;q++){
      float t=q*.523599f,o=t+.523599f;
      float yy=r+r*sin(t),zz=j*d*.65f+r*cos(t),Y=r+r*sin(o),Z=j*d*.65f+r*cos(o);
      float e=k*(w+.085f),u=k*(w-.24f);
      m.quad(black,1,u,yy,zz,e,yy,zz,e,Y,Z,u,Y,Z);
      m.quad(black,1,e,yy,zz,e,Y,Z,e,r,j*d*.65f,e,r,j*d*.65f);
     }
     m.box(k*(w+.09f),r*.53f,j*d*.65f,.015f,.94f*r,r*.47f,0xadb9ca);
    }
   }
   cars[i]=m.done();
  }
 }

 float hill(float xx,float zz){
  if(xx<=14||xx>=50||zz<=71||zz>=109)return 0;
  return 6*sin((xx-14)*.08726646f)*sin((zz-71)*.08267349f);
 }
 float floor(float xx,float zz){
  for(int i=0;i<3;i++){
   float b=xx-i*30,d=zz-18+i*21;
   if(Math.abs(b)<=5&&d>=0&&d<=16)return 5-d*.3125f;
  }
  return hill(xx,zz);
 }
 void impact(float force){
  if(force<4)return;
  damage=Math.min(100,damage+Math.round(force*1.14f));
  crush=Math.min(.38f,crush+force*.005f);
  hit=.24f;
 }
 float drift,roll;
 void tick(float dt){
  int held=keys,i=car;
  float ground=floor(x,z);
  boolean touching=y<=ground+.06f;
  float aim=((held&1)!=0?-1:0)+((held&2)!=0?1:0);
  steer+=(aim-steer)*dt*6.8f;
  boolean hand=(held&16)!=0;
  if(touching){
   if((held&4)!=0)v+=dt*(v<-.3f?20:power[i]*(1-damage*.005f));
   if((held&8)!=0)v-=dt*(v>.3f?18:5);
   float drag=(.56f+.00095f*v*v+(hand?10:0))*dt;
   v-=clamp(v,-drag,drag);
   v=clamp(v,-11,top[i]*(1-damage*.004f));
   float rot=steer*turn[i]*clamp(v/7,-1,1)*(hand?1.58f:1)/(1+.024f*Math.abs(v));
   a+=dt*rot;
   drift+=dt*(-rot-drift*(hand?1.4f:7.6f));
   drift=clamp(drift,-.91f,.91f);
   roll+=dt*(steer*clamp(v/22,-1,1)*4-roll*9);
  }
  float dx=sin(a+drift)*v*dt,dz=-cos(a+drift)*v*dt;
  float nx=x+dx,nz=z+dz;
  boolean crashed=false;
  for(float[] w:walls){
   if(y>w[4])continue;
   float ex=w[2]+1.25f,ez=w[3]+1.25f;
   if(Math.abs(nx-w[0])<ex&&Math.abs(nz-w[1])<ez){
    if(Math.abs(x-w[0])>=ex)nx=x;else nz=z;
    crashed=true;
   }
  }
  float ng=floor(nx,nz);
  if(ng-y>.55f){crashed=true;nx=x;nz=z;ng=ground;}
  if(crashed){
   impact(Math.abs(v));
   v=-.28f*v;
   drift*=.36f;
  }
  x=nx;z=nz;
  if(touching&&ng>=ground-.21f){
   vy=(ng-ground)/dt;
   y=ng;
  }else{
   vy-=dt*16;
   y+=vy*dt;
   if(y<=ng){
    impact(Math.max(0,-vy-6));
    y=ng;vy=0;
   }
  }
  float wanted=touching?clamp((floor(x+sin(a),z-cos(a))-floor(x-sin(a),z+cos(a)))*.5f,-.35f,.35f):clamp(vy*.025f,-.5f,.5f);
  pitch+=(wanted-pitch)*dt*9;
  hit=Math.max(hit-dt,0);
  speed=(int)(Math.abs(v)*3.6f);
 }
 public void onSurfaceCreated(GL10 g,EGLConfig config){
  g.glClearColor(.65f,.82f,.91f,1);
  g.glEnable(GL10.GL_DEPTH_TEST);
  g.glEnableClientState(GL10.GL_VERTEX_ARRAY);g.glEnableClientState(GL10.GL_COLOR_ARRAY);
  g.glEnable(GL10.GL_FOG);g.glFogf(GL10.GL_FOG_MODE,GL10.GL_LINEAR);
  g.glFogf(GL10.GL_FOG_START,41);g.glFogf(GL10.GL_FOG_END,260);
  g.glFogfv(GL10.GL_FOG_COLOR,new float[]{.65f,.82f,.91f,1},0);
  if(world==null)build();
  last=System.nanoTime();
 }
 public void onSurfaceChanged(GL10 g,int w,int h){
  g.glViewport(0,0,w,h);
  g.glMatrixMode(GL10.GL_PROJECTION);
  g.glLoadIdentity();
  GLU.gluPerspective(g,57,(float)w/h,.24f,400);
  g.glMatrixMode(GL10.GL_MODELVIEW);
 }
 public void onDrawFrame(GL10 g){
  long now=System.nanoTime();
  float dt=clamp((now-last)*1e-9f,0,.07f);
  last=now;
  if(reset){
   x=y=a=v=vy=steer=drift=pitch=roll=crush=hit=0;z=60;
   speed=damage=0;reset=false;
  }
  if(!paused){
   while(dt>.000001f){float slice=Math.min(.008f,dt);tick(slice);dt-=slice;}
  }
  g.glClear(GL10.GL_COLOR_BUFFER_BIT|GL10.GL_DEPTH_BUFFER_BIT);
  g.glLoadIdentity();
  float f=sin(a),r=-cos(a);
  int c=cam;
  float dist=c==1?-1.24f:c==2?10:7.4f;
  float ht=c==1?1.7f:c==2?10.7f:3.85f;
  // Raise the chase view at the edge of a block instead of entering its walls.
  if(c!=1){
   float back=dist;
   for(float[] wall:walls){
    if(wall[4]<y+ht)continue;
    for(float sample=1;sample<=back;sample+=.5f){
     if(Math.abs(x-f*sample-wall[0])<wall[2]+.32f&&Math.abs(z-r*sample-wall[1])<wall[3]+.32f){
      back=sample-.5f;
      break;
     }
    }
   }
   if(back<dist){ht+=(dist-back)*.45f;dist=back;}
  }
  float shake=hit*sin(now*.000000095f);
  GLU.gluLookAt(g,x-f*dist+shake,y+ht+shake,z-r*dist,x+f*4,y+(c==1?1.45f:1),z+r*4,0,1,0);
  world.draw(g);
  if(detail)scenery.draw(g);
  if(c!=1){
   g.glPushMatrix();
   g.glTranslatef(x,floor(x,z)+.062f,z);g.glRotatef(-a*57.29578f,0,1,0);
   shadow.draw(g);g.glPopMatrix();
   g.glTranslatef(x,y+.07f,z);g.glRotatef(-a*57.29578f,0,1,0);
   g.glRotatef(pitch*57.3f,1,0,0);g.glRotatef(roll*10,0,0,1);
   g.glScalef(1+crush*.21f,1-crush*.31f,1-crush);
   cars[car].draw(g);
  }
 }
 class Hud extends View {
  final Paint p=new Paint(3);
  final RectF rect=new RectF();
  final int white=0xfff1f5fa, dark=0xc7111b29, lime=0xffcbfa4a;
  float scale=1,w,h;
  final RectF[] controls=new RectF[9];
  final String[] labels={"❮","❯","ГАЗ","ТОРМОЗ","РУЧНИК","КАМЕРА","СБРОС","II","ГАРАЖ"};
  final int[] bits={1,2,4,8,16};
  Hud(){
   super(MainActivity.this);
   for(int i=0;i<9;i++)controls[i]=new RectF();
   p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
   setFocusable(true);
  }
  void box(Canvas c,float x,float y,float width,float height,int fill){
   rect.set(x,y,x+width,y+height);p.setColor(fill);c.drawRoundRect(rect,13,13,p);
  }
  void title(Canvas c,String s,float x,float y,float size,int color){
   p.setTextAlign(Paint.Align.CENTER);p.setColor(color);p.setTextSize(size);c.drawText(s,x,y-(p.descent()+p.ascent())/2,p);
  }
  protected void onSizeChanged(int width,int height,int oldW,int oldH){
   scale=Math.min(width/760f,height/400f);
   w=width/scale;h=height/scale;
   controls[0].set(30,h-113,121,h-22);
   controls[1].set(132,h-113,223,h-22);
   controls[2].set(w-119,h-154,w-30,h-22);
   controls[3].set(w-222,h-126,w-130,h-22);
   controls[4].set(w-335,h-83,w-234,h-22);
   controls[5].set(w-298,18,w-199,66);
   controls[6].set(w-189,18,w-91,66);
   controls[7].set(w-81,18,w-30,66);
   controls[8].set(30,18,134,66);
  }
  protected void onDraw(Canvas c){
   c.scale(scale,scale);
   if(paused){
    c.drawColor(0x9e07111d);
    box(c,w/2-270,h/2-152,540,304,0xf1131c29);
    title(c,"REAL DRIVE  /  MOBILE",w/2,h/2-110,24,white);
    title(c,"Выбери машину",w/2,h/2-68,16,0xffa5b7cd);
    for(int i=0;i<5;i++){
     float b=w/2-245+i*100;
     box(c,b,h/2-41,90,81,i==car?lime:0xff2a3548);
     box(c,b+18,h/2-29,54,10,0xff000000|colors[i]);
     title(c,names[i],b+45,h/2,13,i==car?dark:white);
     title(c,(int)(top[i]*3.6f)+" км/ч",b+45,h/2+21,12,i==car?dark:white);
    }
    title(c,"Задний ход: удерживай тормоз",w/2,h/2+64,13,white);
    box(c,w/2-245,h/2+85,234,49,0xff293a4f);
    title(c,detail?"ГРАФИКА: ВЫСОКАЯ":"ГРАФИКА: НИЗКАЯ",w/2-128,h/2+109,14,white);
    box(c,w/2+11,h/2+85,234,49,lime);
    title(c,"НА ТРАССУ",w/2+128,h/2+109,17,dark);
   }else{
    if(hit>0)c.drawColor(0x25ff4020);
    for(int i=0;i<9;i++){
     RectF b=controls[i];boolean down=i<5&&(keys&bits[i])!=0;
     int fill=down?white:i==2?lime:dark;
     box(c,b.left,b.top,b.width(),b.height(),fill);
     if(i<2){
      float dx=i==0?-9:9,cx=b.centerX(),cy=b.centerY();
      p.setColor(down?dark:white);p.setStrokeWidth(6);p.setStrokeCap(Paint.Cap.ROUND);
      c.drawLine(cx-dx,cy-16,cx+dx,cy,p);c.drawLine(cx-dx,cy+16,cx+dx,cy,p);
     }else title(c,labels[i],b.centerX(),b.centerY(),i==2||i==7?20:14,down||i==2?dark:white);
    }
    box(c,143,18,141,48,dark);
    title(c,names[car],213,34,14,white);
    title(c,"Урон  "+damage+"%",213,51,12,damage>50?0xffff8c64:lime);
    box(c,w/2-67,18,134,48,dark);
    title(c,""+speed,w/2-24,42,30,white);
    title(c,v<-.2f?"R":"км/ч",w/2+33,42,15,lime);
   }
   postInvalidateOnAnimation();
  }
  public boolean onTouchEvent(MotionEvent e){
   int action=e.getActionMasked(),id=e.getActionIndex();
   float xx=e.getX(id)/scale,yy=e.getY(id)/scale;
   if(action==MotionEvent.ACTION_CANCEL){keys=0;return true;}
   boolean tap=action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN;
   if(paused){
    keys=0;
    if(tap&&yy>=h/2-41&&yy<=h/2+40){
     for(int i=0;i<5;i++)if(Math.abs(xx-(w/2-200+i*100))<=45&&i!=car){car=i;reset=true;}
    }else if(tap&&Math.abs(yy-h/2-109)<=25){
     if(Math.abs(xx-w/2+128)<=117)detail=!detail;
     if(Math.abs(xx-w/2-128)<=117)paused=false;
    }
    return true;
   }
   int held=0;
   for(int j=0;j<e.getPointerCount();j++){
    if((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)&&id==j)continue;
    for(int i=0;i<5;i++)if(controls[i].contains(e.getX(j)/scale,e.getY(j)/scale))held|=bits[i];
   }
   keys=held;
   if(tap){
    if(controls[5].contains(xx,yy))cam=(cam+1)%3;
    if(controls[6].contains(xx,yy))reset=true;
    if(controls[7].contains(xx,yy)||controls[8].contains(xx,yy)){paused=true;keys=0;}
   }
   return true;
  }
 }
}

