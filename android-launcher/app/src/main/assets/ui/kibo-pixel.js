'use strict';
(() => {
 const baseIds=['hero_199003','hero_112002','hero_199001','hero_199008','hero_108003','hero_101007'];
 const ids=[...baseIds],views=new Map(),cache=new Map();
 let manifest=null;
 const STORAGE_KEY='azur_pixel_hero';

 function loadImage(path){
  return new Promise((resolve,reject)=>{
   const image=new Image();
   image.onload=()=>resolve(image);
   image.onerror=()=>reject(Error('Missing '+path));
   image.src=path;
  });
 }

 const index=fetch('pixel-kibos/index.json')
  .then(r=>{if(!r.ok)throw Error('Pixel manifest '+r.status);return r.json()})
  .then(j=>{
   manifest=j;
   ids.length=0;
   for(const m of (j.models||[]))ids.push(m.id);
   if(!ids.length)ids.push(...baseIds);
   return j;
  });

 const model=id=>{
  if(!cache.has(id)){
   cache.set(id,index.then(j=>{
    const m=(j.models||[]).find(x=>x.id===id)||(j.models||[])[0];
    if(!m)throw Error('Unknown pixel hero');
    const idleP=Promise.all(m.frames.map(f=>loadImage(f.path)));
    const reactList=Array.isArray(m.reactFrames)&&m.reactFrames.length?m.reactFrames:null;
    const reactP=reactList?Promise.all(reactList.map(f=>loadImage(f.path))):idleP;
    return Promise.all([idleP,reactP]).then(([images,reactImages])=>({...m,images,reactImages}));
   }));
  }
  return cache.get(id);
 };

 class PixelView {
  constructor(canvas){
   this.canvas=canvas;
   this.context=canvas.getContext('2d',{alpha:true});
   let initialId=canvas.dataset.kibo||ids[0];
   if(!String(initialId).startsWith('hero_'))initialId=ids[0];
   if(canvas.id==='hero-kibo'){
    try{
     const saved=localStorage.getItem(STORAGE_KEY);
     if(saved&&String(saved).startsWith('hero_'))initialId=saved;
    }catch(_){}
   }
   this.pendingId=initialId;
   this.modelId='';
   this.loaded=false;
   this.error='';
   this.frames=0;
   this.motion=0;
   this.frameIndex=-1;
   this.visible=false;
   this.activeClip='idle';
   this.token=0;
   this.lastTime=0;
   this.elapsed=0;
   this.seen=new Set();
   canvas.setAttribute('role','img');
   canvas.setAttribute('aria-label','Nhân vật pixel đang chuyển động');
  }

  async load(id){
   const safeId=String(id||'').startsWith('hero_')?id:ids[0];
   this.pendingId=safeId;
   const token=++this.token;
   this.loaded=false;
   try{
    const m=await model(safeId);
    if(token!==this.token)return;
    this.model=m;
    this.modelId=m.id;
    this.frames=0;
    this.motion=0;
    this.frameIndex=-1;
    this.elapsed=0;
    this.lastTime=0;
    this.seen.clear();
    this.activeClip='idle';
    this.loaded=true;
    this.error='';
    this.canvas.classList.add('ready');
    this.canvas.dataset.modelId=m.id;
    this.canvas.dataset.modelKind='hero';
   }catch(e){
    if(token===this.token){
     this.error=String(e.message||e);
     this.canvas.classList.remove('ready');
    }
   }
  }

  select(id){
   const target=String(id||'').startsWith('hero_')?id:ids[0];
   if(this.canvas.id==='hero-kibo'){
    try{localStorage.setItem(STORAGE_KEY,target);}catch(_){}
   }
   if(target!==this.pendingId){this.load(target);}
   else if(this.loaded){this.react();}
  }

  react(){
   if(this.loaded){
    this.activeClip='react';
    this.elapsed=0;
    this.frameIndex=-1;
   }
  }

  update(now){
   const overlays=[...document.querySelectorAll('.overlay')].filter(e=>!e.hidden);
   const top=overlays[overlays.length-1];
   const rect=this.canvas.getBoundingClientRect();
   this.visible=!document.hidden&&this.canvas.getClientRects().length>0&&(!top||top.contains(this.canvas))&&rect.bottom>=0&&rect.top<=innerHeight;
   if(!this.visible){this.lastTime=0;return}
   if(!this.loaded){if(!this.token)this.load(this.pendingId);return}

   const dt=this.lastTime?Math.min(now-this.lastTime,100):0;
   this.lastTime=now;
   this.elapsed+=dt;

   const isReact=this.activeClip==='react';
   const seq=isReact&&this.model.reactImages?this.model.reactImages:this.model.images;
   const ms=isReact?105:(this.model.frameDurationMs||190);
   if(isReact&&this.elapsed>=ms*seq.length*2){
    this.activeClip='idle';
    this.elapsed=0;
    this.frameIndex=-1;
   }

   const activeSeq=this.activeClip==='react'&&this.model.reactImages?this.model.reactImages:this.model.images;
   const activeMs=this.activeClip==='react'?105:(this.model.frameDurationMs||190);
   const n=Math.floor(this.elapsed/activeMs)%activeSeq.length;
   const ratio=Math.min(devicePixelRatio||1,2);
   const w=Math.max(1,Math.round(rect.width*ratio));
   const h=Math.max(1,Math.round(rect.height*ratio));
   const renderKey=this.activeClip+':'+n;
   if(renderKey===this.frameIndex&&this.canvas.width===w&&this.canvas.height===h)return;

   this.canvas.width=w;
   this.canvas.height=h;
   const ctx=this.context;
   ctx.imageSmoothingEnabled=false;
   ctx.clearRect(0,0,w,h);

   const maxW=Math.max(...activeSeq.map(i=>i.width));
   const maxH=Math.max(...activeSeq.map(i=>i.height));
   const fit=Math.min((w-6)/maxW,(h-6)/maxH);
   const scale=fit>=1?Math.floor(fit):Math.max(0.2,fit);
   const im=activeSeq[n];
   const dw=Math.max(1,Math.round(im.width*scale));
   const dh=Math.max(1,Math.round(im.height*scale));
   const baseY=Math.round((h-maxH*scale)/2+(maxH-im.height)*scale);
   ctx.drawImage(im,Math.round((w-dw)/2),baseY,dw,dh);

   if(this.frameIndex!==renderKey)this.motion++;
   this.frameIndex=renderKey;
   this.frames++;
   this.seen.add(n);
  }

  stats(){
   let pixels=0,coloredPixels=0;
   if(this.loaded&&this.visible){
    const data=this.context.getImageData(0,0,this.canvas.width,this.canvas.height).data;
    for(let i=0;i<data.length;i+=4){
     if(data[i+3]>24){
      pixels++;
      if(Math.max(data[i],data[i+1],data[i+2])-Math.min(data[i],data[i+1],data[i+2])>25)coloredPixels++;
     }
    }
   }
   return {
    id:this.canvas.id,
    renderKind:'original-pixel-sprites',
    modelId:this.modelId,
    modelKind:'hero',
    loaded:this.loaded,
    error:this.error,
    frames:this.frames,
    motion:this.motion,
    visible:this.visible,
    activeClip:this.activeClip,
    frameIndex:this.frameIndex,
    seenFrames:this.seen.size,
    sourceFrames:this.model?.images.length||0,
    reactFrames:this.model?.reactImages?.length||0,
    totalModels:ids.length,
    pixels,
    coloredPixels,
    smoothing:this.context.imageSmoothingEnabled
   };
  }
 }

 function attach(){
  for(const c of document.querySelectorAll('canvas[data-kibo]')){
   if(!views.has(c.id))views.set(c.id,new PixelView(c));
  }
 }

 window.AzurKibo={
  ids,
  attach,
  select(canvas,id){attach();views.get(canvas)?.select(id);},
  next(canvas){
   attach();
   const v=views.get(canvas);
   if(!v)return;
   const idx=ids.indexOf(v.pendingId);
   const nextId=ids[(idx+1)%ids.length];
   v.select(nextId);
   return {id:nextId,index:((idx+1)%ids.length)+1,total:ids.length};
  },
  react(canvas){views.get(canvas)?.react();},
  diagnostics(){return [...views.values()].map(v=>v.stats());}
 };

 let last=0;
 function tick(t){
  requestAnimationFrame(tick);
  if(t-last<1000/24)return;
  last=t;
  for(const v of views.values())v.update(t);
 }
 document.addEventListener('DOMContentLoaded',()=>{attach();requestAnimationFrame(tick);});
})();
