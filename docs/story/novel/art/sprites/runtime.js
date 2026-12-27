/* Seventh Board modular sprite runtime. No network/engine dependencies.
 * Works with ordinary browser DOM, or resolve() from Node/other JS runtimes. */
(function(root){
  'use strict';
  function resolve(manifest,state){
    if(!manifest||!state)throw new Error('Sprite manifest and state required');
    const c=manifest.characters?.[state.character];
    if(!c)throw new Error('Unknown character: '+state.character);
    const emotion=state.emotion??'neutral', head=c.heads[emotion];
    if(!head)throw new Error('Unknown emotion: '+emotion);
    let bodyId=state.body;
    if(!bodyId){
      const matches=Object.entries(c.bodies).filter(([,b])=>
        (!state.outfit||b.outfit===state.outfit)&&(!state.pose||b.pose===state.pose));
      if(!matches.length)throw new Error('Unsupported outfit/pose for '+c.id);
      if(matches.length>1&&(state.pose||state.outfit))throw new Error('Ambiguous outfit/pose: specify body id or pose');
      bodyId=matches[0][0];
    }
    const body=c.bodies[bodyId];
    if(!body)throw new Error('Unknown body: '+bodyId);
    const headPosition=[body.headAnchor[0]-head.anchor[0],body.headAnchor[1]-head.anchor[1]];
    return {character:c.id,name:c.name,body:bodyId,emotion,outfit:body.outfit,pose:body.pose,
      canvas:c.canvas,floor:c.floor,layers:[
        {file:body.file,position:body.position,size:body.size},
        {file:head.file,position:headPosition,size:head.size}
      ]};
  }
  function mount(target,manifest,state,base=''){
    const sprite=resolve(manifest,state),[w,h]=sprite.canvas;
    const fragment=target.ownerDocument.createDocumentFragment();
    for(const layer of sprite.layers){
      const image=target.ownerDocument.createElement('img');
      image.src=base+layer.file;
      image.alt='';image.draggable=false;
      const [x,y]=layer.position,[iw,ih]=layer.size;
      Object.assign(image.style,{position:'absolute',left:x/w*100+'%',top:y/h*100+'%',
        width:iw/w*100+'%',height:ih/h*100+'%',imageRendering:'pixelated',pointerEvents:'none'});
      fragment.append(image);
    }
    Object.assign(target.style,{position:'relative',aspectRatio:w+' / '+h});
    target.setAttribute('role','img');target.setAttribute('aria-label',sprite.name);
    target.replaceChildren(fragment);
    return sprite;
  }
  const api=Object.freeze({resolve,mount});
  if(typeof module!=='undefined'&&module.exports)module.exports=api;
  else root.SeventhBoardSpriteRuntime=api;
})(typeof globalThis!=='undefined'?globalThis:this);
