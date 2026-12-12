'use strict';
function bay() {
  const g=layer(), r=random(129), horizon=567, sunX=1108;
  rect(g,0,0,W,H,sky(g,0,horizon,'#302b62',[.36,'#a25285'],[.67,'#ff8368'],[.86,'#ffbb77'],'#ffdf95'));
  glow(g,sunX,405,790,'#ffd57f','#ff855b80','#f4595700');
  // Backlit streamers of high cloud.
  for(let i=0;i<65;i++){
    const x=r()*W,y=r()*490,w=20+r()*225;
    for(let j=0;j<20;j++){
      rect(g,x+r()*w*.65,y+r()*r()*13,r()*w*.55,r()*2,'#ffdbab12');
    }
  }
  glow(g,sunX,404,235,'#fffcc0','#ffdd8f70','#ffb66700');
  disc(g,sunX,404,130,sky(g,270,525,'#fffadb','#ffeca2','#ffbd6b'));
  for(let i=0;i<22;i++){
    const y=380+r()*120,x=930+r()*300;
    path(g,[[x-90,y],[x+40,y-2],[x+110,y+1],[x,y+2]],'#ff95524d');
  }
  rect(g,0,0,W,horizon,stops(g.createLinearGradient(0,0,960,270),['#221f4cc4','#241c4d72','#65225c00']));
  function land(seed,base,slope,amp,shade,foliage){
    const noise=ridge(seed);
    const top=x=>base + amp*noise(17+x/193)-slope*pow(abs(x-1050)/1050,1.3);
    const p=[[0,horizon]];
    for(let x=0;x<=W;x+=2) p.push([x,top(x)]);
    path(g,[...p,[W,horizon]],shade);
    if(foliage) for(let x=0;x<W;x+=1+r()*3) {
      const y=top(x),h=(.3+pow(r(),4))*foliage;
      path(g,[[x-h*.23,y+5],[x,y-h],[x+h*.24,y+4]],shade);
    }
  }
  land(4,487,112,102,sky(g,350,525,'#aa496695','#f79a6f'),0);
  land(399,517,130,76,sky(g,350,545,'#703968','#e17264'),0);
  land(39,547,133,66,sky(g,420,563,'#582550','#b1465c'),7);
  land(45,597,213,70,sky(g,400,566,'#2c214c','#89325c'),12);
  land(254,655,170,87,sky(g,429,566,'#201936','#4c2046'),21);
  glow(g,1080,524,430,'#ffbf6a5e','#ff913200');
  // Water is built from narrow reflected slices and separate glints.
  const water=layer(W,H-horizon);
  rect(water,0,0,W,H,sky(water,0,H-horizon,'#ffac80','#ac4664','#252049'));
  water.save();water.scale(1,-1);water.globalAlpha=.72;
  water.drawImage(g.canvas,0,-horizon);water.restore();
  rect(water,0,0,W,H,sky(water,0,340,'#ffbe7900','#471a5526','#120f35d9'));
  for(let i=0;i<4900;i++){
    const y=r()*333;
    rect(water,r()*W,y,2+r()*40,.5+r()*1.3,r()<.5?'#ffcd970f':'#100f2714');
  }
  const front=layer();
  // Small pine-covered spits, their lower edges lost in shadow.
  function pine(x,y,h,color,lean){
    const tx=t=>x+h*t*lean;
    path(front,[[x-h*.026,y],[tx(1),y-h],[x+h*.026,y]],color);
    for(let i=0;i<62;i++){
      const t=r()*.86+.13, side=r()<.5?1:-1;
      const dx=side*h*(1-t)*(.07+.19*r()), a=tx(t),b=y-h*t;
      path(front,[[a,b-h*.09],[a+.57*dx,b],[a+dx,b+.13*h*(1-t)],[a,b+h*.025]],color);
    }
  }
  for(const [side,y,limit,rise,shade] of [[1,598,313,78,'#301633'],[-1,627,433,42,'#201733'],[1,775,350,127,'#141129'],[-1,895,665,150,'#110e23'],[1,930,533,217,'#0e0d20']]){
    const f=ridge(y),coast=[[side===1?W:0,y]];
    for(let i=0;i<=limit;i++){
      const x=side===1?W-i:i,t=(1-i/limit),b=y-t*(rise+45*f(i/45));
      coast.push([x,b]);
      if(r()<.25) pine(x,b+3,(4+60*r()*r())*t+4,shade,(r()-.5)*.25);
    }
    path(front,coast,shade);
    for(let j=0;j<40;j++) rect(front,side===1?W-limit+r()*155:r()*limit,y+r()*5,10+r()*88,1.5,shade);
  }
  for(const [x,y,h] of [[71,830,252],[2,796,339],[218,840,152],[1545,767,349],[1489,760,202],[1612,750,530],[1410,787,144]])pine(x,y,h,'#100e23',(r()-.5)*.22);
  grain(front,408,20);
  for(let y=0;y<H-horizon;y+=2) {
    const shift=(.25+y/36)*(sin(.124*y)+sin(.52*y)+.5*sin(y*2.21));
    g.drawImage(water.canvas,24+shift,y,W-48,2,0,horizon+y,W,2);
  }
  g.drawImage(front.canvas,0,0);
  return g.canvas;
}
