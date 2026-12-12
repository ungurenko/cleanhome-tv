'use strict';
function orbit(){
  const g=layer(),r=random(380),cx=800,cy=450,radius=302,tilt=-.334;
  const cosmos=layer(800,450);
  const texture=cosmos.createImageData(800,450);
  // A dust lane winding through the background.
  const hash=Float32Array.from({length:65536},r);
  function noise(x,y){
    const ix=floor(x),iy=floor(y),u=x-ix,v=y-iy;
    const k=(ix+iy*237)&65535;
    return mix(mix(hash[k],hash[(k+1)&65535],u*u*(3-2*u)),
      mix(hash[(k+237)&65535],hash[(k+238)&65535],u*u*(3-2*u)),v*v*(3-2*v));
  }
  function clouds(x,y){
    let n=0,a=.56;
    for(let i=0;i<6;i++) {
      n+=a*noise(x,y);
      const tmp=x*1.73-y;
      y=x+1.73*y;x=tmp;a*=.53;
    }
    return n;
  }
  for(let y=0;y<450;y++) for(let x=0;x<800;x++){
    const u=x/800,v=y/450, k=(y*800+x)*4;
    const h=clouds(u*5,v*5);
    const f=clouds(u*4+h*1.6,v*7+h*1.9);
    const band=v-.81+.65*u+.18*(h-.55);
    const a=pow(f,3.8)*Math.exp(-band*band*12)*(0.42+1.3*h);
    texture.data[k]=3+a*(106+101*u);
    texture.data[k+1]=6+a*(142-70*u);
    texture.data[k+2]=18+a*(309-45*u);
    texture.data[k+3]=255;
  }
  cosmos.putImageData(texture,0,0);
  g.drawImage(cosmos.canvas,0,0,W,H);

  for(let i=0;i<4000;i++){
    const x=r()*W,y=r()*H,s=.22+pow(r(),8)*1.2;
    g.globalAlpha=.22+r()*.65;
    disc(g,x,y,s,r()>.36?'#c3daff':'#efd2c6');
  }
  g.globalAlpha=1;
  g.translate(cx,cy);g.rotate(tilt);
  glow(g,-186,-50,506,'#308cfa8a','#2e63e344','#1323ae00');
  glow(g,265,80,480,'#ff81598a','#fe52751b','#be2fa100');
  g.save();g.scale(1,.21);
  const bands=ridge(671,5);
  g.globalCompositeOperation='lighter';
  for(let d=352;d<1030;d+=.75){
    const k=clamp(.65+bands(d/30)),a=clamp(1.75-d/605);
    let alpha=.36*k*a;
    if((d>470&&d<487)||(d>729&&d<815)||(d>643&&d<653))alpha*=.045;
    if(d>580&&d<606)alpha*=.28;
    if(d<390)alpha*=.18;
    if(d>825)alpha*=.42;
    if([438,469,492,580,641,721,820,914].includes(floor(d)))alpha=.88;
    g.globalAlpha=clamp(alpha);
    const col=stops(g.createLinearGradient(-d,-.28*d,d,.28*d),
      ['#538fff','#eaeaff','#98cfff','#a586ff','#ffc397','#ff8876']);
    g.beginPath();g.arc(0,0,d,0,TAU);g.lineWidth=.93;g.strokeStyle=col;g.stroke();
  }
  g.restore();
  for(let i=0;i<6800;i++){
    const a=r()*TAU,b=350+r()*620;
    const x=b*cos(a),y=b*.21*sin(a)+(r()-.5)*61*r();
    g.globalAlpha=r()*.72;
    disc(g,x,y,.3+r()*.88,x<0?'#99d6ff':'#ffc6b2');
  }
  g.globalAlpha=1;
  g.rotate(-tilt);
  // Rim lighting, with the brightest point on the top-left limb.
  const rim=stops(g.createLinearGradient(-195,-230,210,229),['#a7f3ff','#4372fd','#6b55db','#d57bb1','#ffbc78']);
  g.strokeStyle=rim;
  for(const [w,a] of [[45,.1],[24,.23],[12,.45],[4,.77]]){
    g.shadowColor='#6197ff';g.shadowBlur=w;g.globalAlpha=a;g.lineWidth=w*.51;
    g.beginPath();g.arc(0,0,radius,0,TAU);g.stroke();
  }
  g.shadowBlur=0;g.globalAlpha=1;
  disc(g,0,0,radius,'#070d1d');
  glow(g,0,0,radius,'#060915',[.78,'#080e20'],[.93,'#0e1934'],[.98,'#1b3260'],'#4874be');
  g.save();g.beginPath();g.arc(0,0,radius,0,TAU);g.clip();
  glow(g,212,254,322,'#ff8947a6','#a4394808','#97174800');
  glow(g,-180,-254,328,'#55ceff6b','#134cdb1a','#3488ff00');
  g.restore();
  glow(g,-179,-244,160,'#f1ffffed',[.1,'#a8e9ffae'],[.4,'#67d1ff38'],'#008bff00');
  glow(g,201,228,105,'#ffdbb680','#ff873500');
  for(let i=0;i<60;i++){
    const major=i%5===0;
    g.rotate(TAU/60);
    path(g,[[0,-272],[0,-(major?250:264)]],major?'#f2f6ff':'#98bce0a6',major?4:1.75);
  }
  for(const [num,x,y] of [['12',0,-201],['3',218,15],['6',0,230],['9',-218,15]]){
    text(g,num,x,y,'300 44px Outfit','#e6f4ff','center');
  }
  g.resetTransform();
  grain(g,281,13);
  return g.canvas;
}
