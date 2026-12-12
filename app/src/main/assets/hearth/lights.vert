attribute vec4 pos;
uniform float time;
uniform vec2 crop;
uniform float scale;
varying mediump vec3 color;
varying mediump float kind;
void main(){
 float a=time*6.2831853;
 float seed=fract(pos.x*.13171+pos.y*.37435);
 vec2 p=pos.xy;
 float size=pos.z;
 kind=pos.w;
 float u=.5+.5*cos(a*(3.+floor(seed*7.))+43.*seed);
 float v=.5+.5*sin(a*(2.+floor(seed*3.))+p.x*.018+p.y*.013);
 color=vec3(1.,.57,.22)*(.05+.72*u*u*v+.21*v);
 if(kind==1.){
   color=vec3(1.,.8,.53)*(.055+1.23*pow(u,7.)*v);
   size*=.6+.4*u;
 }else if(kind==2.){
   float age=fract(time*(9.+floor(seed*9.))+p.y);
   p=vec2(180.+(seed-.5)*95.+12.*sin(a*15.+seed*92.)*age+age*22.,467.-age*(122.+seed*80.));
   color=vec3(1.,.42,.09)*smoothstep(0.,.09,age)*(1.-smoothstep(.2,1.,age))*(.5+.5*sin(age*13.+seed*7.));
 }else if(kind==3.){
   p+=vec2(sin(a*2.+seed*42.)*19.,cos(a+seed*31.)*31.);
   color=vec3(1.,.73,.39)*u*u*.54;
 }
 gl_Position=vec4((p/vec2(1376.,768.)-.5)*vec2(2.,-2.)/crop,0.,1.);
 gl_PointSize=size*scale;
}
