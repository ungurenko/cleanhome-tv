'use strict';
// Pixel scenery at 480 × 270. Integer scan lines keep the silhouettes crisp.
function north(){
  const g=layer(480,270), r=random(9127);
  const box=(x,y,w,h,color)=>rect(g,floor(x),floor(y),floor(w),floor(h),color);
  function slope(x,y,x2,y2,h,color){
    for(let i=x;i<=x2;i++)box(i,mix(y,y2,(i-x)/(x2-x)),1,h,color);
  }
  box(0,0,480,270,sky(g,0,165,'#090d31','#182766','#3e5096','#f095aa'));
  // Northern lights in soft vertical curtains.
  for(let j=0;j<3;j++){
    const f=ridge(3+j,5);
    for(let x=0;x<480;x++){
      const y=floor(35+21*j+18*sin(x/48+j)+9*cos(x/21)+9*f(x/125));
      const a=clamp(.27+.6*sin(x/68-3+j*.24)+.24*f(x/14)+r()*.12);
      g.globalAlpha=a*(j===0?.85:.57);
      const color=j===2?'#74fff0':'#48ebbd';
      box(x,y-65,1,71,sky(g,y-65,y+6,color+'00',[.66,color+'4b'],[.89,color+'92'],color+'00'));
    }
  }
  g.globalAlpha=1;
  for(let i=0;i<640;i++){
    const x=r()*480,y=r()*132;
    g.globalAlpha=r()*.8;box(x,y,1,1,'#e1faff');
    if(i%38===0) {
      box(x-1,y,3,1,'#a4fff7');box(x,y-1,1,3,'#efffff');
    }
  }
  g.globalAlpha=1;
  // A small moon above the roof.
  glow(g,352,55,49,'#afe2ff68','#849fff00');
  for(let y=-13;y<=13;y++){
    const edge=floor(sqrt(173-y*y));
    const cut=floor(sqrt(Math.max(0,173-(y+5)**2)));
    box(352-edge,55+y,Math.min(edge*2+1,edge+8-cut),1,'#fff6d0');
  }
  for(const [k,base,shade,snow] of [[15,130,'#454e94','#a7b3ea'],[63,153,'#263671','#6c89cb']]){
    const f=ridge(k), m=x=>base-38*abs(f(x/55))-23*abs(sin(x/31));
    for(let x=0;x<480;x++){
      const top=floor(m(x));
      box(x,top,1,100,shade);
      const d=m(x+4)-m(x-4);
      if(d<0)box(x,top,1,1+floor(-d*.8+r()*4),snow);
    }
  }
  const pine=(x,y,h,dark,ice,detail)=>{
    box(x-h*.021,y-h*.85,h*.05+1,h*.85,dark);
    for(let i=0;i<7;i++){
      const top=floor(y-h+i*h*.11);
      const width=h*(.042+i*.025);
      for(let j=-floor(width);j<=width;j++){
        const a=abs(j)/width;
        const peak=top+floor(h*.17*a**.7+r()*h*.025);
        const length=floor(h*(.19-a*.065));
        box(x+j,peak,1,length,dark);
        if(ice&&a<.92)box(x+j,peak,1,floor(h*(.048+r()*.02)*(1-.6*a)),ice);
        if(detail&&a<.7&&r()>.24)box(x+j,peak,1,h*.023,detail);
      }
    }
  };
  for(let i=0;i<2;i++)for(let x=0;x<480;x+=2+floor(r()*5)){
    const y=167+15*i+10*sin(x/34);
    pine(x,y,18+r()*41,i?'#132354':'#273979',null);
  }
  for(let x=0;x<480;x++) {
    const y=163+10*sin(x/46-1);
    box(x,y,1,140,sky(g,164,258,'#9fb5fa','#647fcd','#363c86'));
    box(x,y,1,3,'#c7d7ff');
  }
  for(const [x,y,h] of [[8,191,133],[51,182,74],[91,179,55],[139,182,38],[425,185,101],[470,189,145],[388,171,66],[216,188,58]]){
    pine(x,y,h,'#101945','#354c89','#86a7ef');
  }
  // Lit snow and tracks leading away from the door.
  glow(g,319,204,82,'#ffc075df','#ff8d8a44','#f4778400');
  for(let y=198;y<270;y++){
    const t=(y-198)/72,x=323+53*sin(4*t)-67*t;
    box(x-8-27*t-r()*5,y,16+55*t+r()*6,1,y%6?'#dda5be':'#ffcac6');
    box(x-12-27*t-r()*6,y,6,1,'#a18ec5');
    if(y%5===1)box(x+(y%2?1:-1)*t*12,y,2+t*9,2,'#9477a2');
  }
  // Cabin in two planes, hand-hewn logs, deep eaves and snowy shingles.
  box(248,156,132,48,'#281635');
  for(let j=0;j<12;j++){
    box(249,157+j*4,50,3,'#653048');
    box(299,157+j*4,80,3,'#aa4b35');
    for(let k=0;k<8;k++)box(300+r()*73,157+j*4,r()*8,1,'#dc6839');
    box(296,157+j*4,5,3,'#542238');
    box(249,157+j*4,3,3,'#a04a37');
  }
  for(let x=-42;x<=42;x++){
    const y=floor(105+1.23*abs(x));
    box(338+x,y,1,158-y,'#8a392c');
    for(let j=0;j<158-y;j+=4)box(338+x,157-j,1,1,'#572032');
  }
  box(266,108,16,34,'#50243e');box(269,109,12,25,'#a7483b');
  for(let i=0;i<7;i++)box(267,110+i*4,14,1,'#522139');
  box(263,103,21,6,'#291738');box(262,101,22,4,'#a3bbff');box(263,100,20,2,'#f1f3ff');
  for(let i=0;i<=54;i++){
    const x=275-i*.72;
    box(x,103+i,66+i*.02,1,i<48?'#3f4779':'#251735');
    if(i<47)box(x,102+i,64,1,i<6?'#edf3ff':'#8ca5ec');
    if(i<44)box(x+8+r()*44,102+i,r()*15,1,'#c0d0f9');
  }
  box(234,148,60,8,'#7186ce');box(234,148,61,3,'#d7e8ff');
  for(let j=0;j<2;j++){
    const x=j?338:287,y=j?101:155,xx=j?389:338,yy=j?155:101;
    slope(x,y,xx,yy,12,'#321a34');slope(x,y-4,xx,yy-4,6,'#f2f6ff');slope(x,y,xx,yy,4,'#8fa6e7');
  }
  function windowAt(x,y,w,h){
    glow(g,x+w/2,y+h/2,w*1.65,'#ffb03fbb','#ff672000');
    box(x-3,y-3,w+6,h+7,'#3b1a2e');
    box(x,y,w,h,sky(g,y,y+h,'#ff9635','#fff5a2'));
    box(x+w/2-1,y,2,h,'#793222');box(x,y+h*.42,w,2,'#793222');
    box(x-4,y+h+2,w+8,2,'#b7baf1');
  }
  windowAt(262,167,20,22);windowAt(346,166,22,23);windowAt(330,128,15,15);
  box(308,163,26,41,'#32182a');box(311,165,20,38,'#773025');windowAt(315,170,12,12);
  box(326,189,2,2,'#ffd57f');
  box(304,201,34,4,'#452038');box(300,205,41,3,'#63405b');
  box(300,205,41,1,'#fddac0');
  // A string of bulbs with small pools of light under the eaves.
  for(let i=0;i<26;i++){
    const x=238+i*6,y=i<9?156+4*sin(PI*i/9):111+abs(x-338)*1.04;
    glow(g,x,y,8,'#ffc548bb','#ff7a0a00');box(x-1,y,2,2,'#fff4ad');
  }
  for(let j=0;j<200;j++)box(480*r(),204+66*r(),r()*7,1,'#c2d5ff5a');
  for(const [x,y,h] of [[197,207,67],[136,205,56],[410,213,101],[454,238,156],[20,234,159],[89,218,101]]){
    pine(x,y,h,'#0e133b','#304789','#708dd1');
  }
  for(let x=0;x<480;x++){
    const y=200+77*sin(PI*x/490)+4*sin(x/23);
    if(x<209||x>326) {
      box(x,y,1,95,'#4e69ba');box(x,y,1,4,'#a2bafa');
    }
  }
  for(const [x,y,h] of [[-8,287,194],[54,284,113],[103,291,80],[474,294,190],[401,279,72],[376,291,56]]){
    pine(x,y,h,'#080e2d','#213369','#485fa7');
  }
  // Short wooden fence and amber lantern.
  for(let i=0;i<5;i++){
    const x=104+i*25,y=210+i*5;
    slope(x,y,x+25,y+5,5,'#201636');slope(x,y-2,x+25,y+3,3,'#c0cbff');
    slope(x,y+12,x+25,y+17,4,'#211633');
    box(x,y-5,6,48,'#281839');box(x-1,y-7,8,4,'#cedbff');
  }
  box(227,195,5,84,'#281637');box(222,188,15,19,'#19152e');box(225,191,9,13,'#fff1a7');
  glow(g,229,197,36,'#ffcf6dcb','#ffad4744','#ff743500');box(220,186,19,3,'#3c2540');box(221,184,17,3,'#d1e1ff');
  glow(g,90,90,140,'#0b153aca','#16275400');
  return g.canvas;
}
