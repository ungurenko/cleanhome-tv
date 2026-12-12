attribute vec2 pos;
varying mediump vec2 uv;
uniform vec2 crop;
void main(){
 uv=vec2(.5)+vec2(.5,-.5)*pos*crop;
 gl_Position=vec4(pos,0.,1.);
}
