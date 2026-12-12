// The three scenes use a 1600 × 900 stage. Keep the landscape in a separate
// canvas so that only moving elements and the clock need repainting.
'use strict';
const W = 1600, H = 900, TAU = Math.PI * 2;
const {sin, cos, abs, floor, pow, sqrt, PI} = Math;
function layer(w=W, h=H) {
  const el=document.createElement('canvas');
  el.width=w; el.height=h;
  return el.getContext('2d');
}
function random(seed) {
  return () => (seed = Math.imul(1664525,seed)+1013904223>>>0) / 4294967296;
}
const mix=(a,b,t)=>a+(b-a)*t;
const clamp=t=>Math.max(0,Math.min(1,t));
function ridge(seed, octaves=7) {
  const r=random(seed), samples=Array.from({length:4096},()=>r()-.5);
  return x=>{
    let n=0, amp=1;
    for(let i=0;i<octaves;i++){
      const k=floor(x),u=x-k;
      n+=amp*mix(samples[k&4095],samples[(k+1)&4095],u*u*(3-2*u));
      x=x*2.08+182; amp*=.54;
    }
    return n;
  };
}
function stops(g,colors){
  colors.forEach((v,i)=>Array.isArray(v)? g.addColorStop(...v):g.addColorStop(i/(colors.length-1),v));
  return g;
}
function sky(ctx,y0,y1,...colors){return stops(ctx.createLinearGradient(0,y0,0,y1),colors)}
function rect(ctx,x,y,w,h,color){ctx.fillStyle=color;ctx.fillRect(x,y,w,h)}
function disc(ctx,x,y,r,color){
  ctx.fillStyle=color;ctx.beginPath();ctx.arc(x,y,r,0,TAU);ctx.fill();
}
function glow(ctx,x,y,r,...colors){
  disc(ctx,x,y,r,stops(ctx.createRadialGradient(x,y,0,x,y,r),colors));
}
function path(ctx,points,color,width=0){
  ctx.beginPath();
  points.forEach(([x,y])=>ctx.lineTo(x,y));
  if(width){ctx.lineWidth=width;ctx.strokeStyle=color;ctx.stroke()}
  else {ctx.fillStyle=color;ctx.fill()}
}
function grain(ctx,seed,strength) {
  const tile=layer(256,256), raw=tile.createImageData(256,256),rand=random(seed);
  for(let i=0;i<raw.data.length;i+=4){
    const v=rand();
    raw.data[i]=raw.data[i+1]=raw.data[i+2]=v>.5?255:0;
    raw.data[i+3]=abs(v-.5)*strength;
  }
  tile.putImageData(raw,0,0);
  rect(ctx,0,0,ctx.canvas.width,ctx.canvas.height,ctx.createPattern(tile.canvas,'repeat'));
}
function text(ctx,value,x,y,font,color,align='left',spacing=0){
  ctx.font=font;ctx.fillStyle=color;ctx.textAlign=align;
  ctx.letterSpacing=spacing+'px';ctx.fillText(value,x,y);
  ctx.letterSpacing='0px';
}
