precision mediump float;
varying mediump vec3 color;
varying mediump float kind;
void main(){
 vec2 d=abs(gl_PointCoord*2.-1.);
 float r=length(d);
 float halo=max(0.,1.-r);
 float power=halo*halo*halo*.55+exp(-r*13.);
 if(kind==1.){
  float ray=max(0.,1.-min(d.x,d.y)*50.);
  power+=ray*ray*halo*halo+.64*exp(-r*18.);
 }else if(kind>1.5){
  power=halo*halo;
 }
 gl_FragColor=vec4(color*power,1.);
}
