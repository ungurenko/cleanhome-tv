#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying mediump vec2 uv;
uniform sampler2D room;
uniform float time;
const float tau=6.2831853;
float hash(vec2 p){
 vec3 a=fract(vec3(p.xyx)*vec3(.1031,.1030,.0973));
 a+=dot(a,a.yzx+33.33);
 return fract((a.x+a.y)*a.z);
}
float noise(vec2 p){
 vec2 i=floor(p),f=fract(p);
 f=f*f*(3.-2.*f);
 return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
float glow(vec2 p,vec2 c,vec2 size){
 vec2 d=(p-c)/size;
 return max(0.,1.-dot(d,d));
}
float band(float x,float l,float r){
 return smoothstep(l-4.,l+3.,x)*(1.-smoothstep(r-3.,r+4.,x));
}
float snow(vec2 p,float width,float speed,float seed,float r){
 float a=time*tau;
 vec2 v=p/width;
 v.x+=.43*sin(a*2.+seed)+.22*cos(a*3.+seed+.24*v.y);
 v.y-=speed*time;
 vec2 id=floor(v);id.y=mod(id.y,speed);
 float h=hash(id+seed),k=hash(id.yx-seed);
 vec2 d=fract(v)-vec2(.24+.52*h+.15*sin(a*(1.+floor(4.*k))+h*45.),.18+.64*k);
 d*=width/(r*(.45+.65*k));
 return (1.-smoothstep(0.,1.,dot(d,d)))*(.3+.7*h)*(.72+.28*sin(a*3.+k*45.));
}
float rising(vec2 q,float phase){
 // Advect texture upwards and crossfade between two noise patches.
 float u=fract(phase),v=fract(phase+.5);
 return mix(noise(q-vec2(0.,u*9.)),noise(q+vec2(31.,-v*9.)),abs(2.*u-1.));
}
float flame(vec2 p,float a){
 float h=clamp(p.y,0.,1.4);
 vec2 q=vec2(p.x*3.4,h*2.7);
 float n=rising(q,a/tau*3.);
 float b=rising(q*2.1+n,a/tau*6.);
 float c=rising(q*4.5+b,a/tau*12.);
 float sway=h*(.12*sin(2.*a+3.*h)+.48*(n-.5));
 float x=abs(p.x+sway);
 return .86-h-x*(1.09+.8*h)+(.36+h*.19)*(n*1.6+b*.96+c*.44-1.6);
}
void main(){
 vec2 p=uv*vec2(1376.,768.);
 vec3 col=texture2D(room,uv).rgb;
 float a=time*tau;
 float beat=.46*sin(31.*a)+.27*sin(58.*a+1.)+.18*sin(97.*a+2.)+.09*cos(131.*a);
 float slow=.5+.5*sin(a*5.+.6*sin(a*3.));
 float light=glow(p,vec2(182.,435.),vec2(345.,318.));
 col*=.94+.045*slow+light*light*(.045+.15*beat);
 col+=vec3(.11,.043,.011)*light*light*(.45+beat*.55);
 col+=vec3(.056,.026,.008)*glow(p,vec2(935.,516.),vec2(372.,248.))*(.5+.5*sin(7.*a));
 if(p.x>910. && p.y<365.){
   float x=p.x-p.y*.016;
   float mask=band(x,926.,1028.)+band(x,1036.,1148.)+band(x,1211.,1331.)+smoothstep(1340.,1346.,x);
   mask*=1.-band(p.y+.042*(p.x-920.),163.,175.);
   mask*=1.-smoothstep(318.,351.,p.y+.031*(p.x-1190.));
   float s=snow(p,28.,14.,11.,1.5)*.37+snow(p,46.,15.,32.,2.8)*.55+snow(p,72.,17.,84.,4.6)*.62+snow(p,112.,15.,67.,7.8)*.34;
   col+=vec3(.81,.91,1.)*mask*s*(1.-col);
 }
 if(p.x<305. && p.x>85. && p.y>256. && p.y<490.){
   vec2 f=vec2((p.x-186.)/55.,(481.-p.y)/118.);
   float m=glow(p,vec2(185.,410.),vec2(66.,101.))*smoothstep(0.,.17,f.y);
   col=mix(col,vec3(.104,.048,.021)+col*.045,smoothstep(.04,.42,m)*.99);
   float t=a*6.;
   float heat=max(flame(vec2(f.x-.05+f.y*.17,f.y),t),
       max(flame(vec2((f.x+.42)*1.7,f.y*1.87),t+2.),
           flame(vec2((f.x-.38)*2.,f.y*1.49),t+4.)));
   float base=smoothstep(-.045,.09,f.y)*smoothstep(.0,.13,f.y+.15*f.x+.065);
   float edge=smoothstep(-.26,.21,heat);
   vec3 tint=mix(vec3(1.,.32,.08),vec3(1.,.8,.47),smoothstep(.04,.55,heat));
   col+=base*edge*vec3(.39,.15,.025);
   float veins=rising(f*vec2(7.,3.)+heat*.45,time*21.);
   col=mix(col,tint+vec3(.04,.13,.21)*veins,base*smoothstep(-.085,.14,heat)*(.44+.56*veins));
 }
 gl_FragColor=vec4(col,1.);
}
