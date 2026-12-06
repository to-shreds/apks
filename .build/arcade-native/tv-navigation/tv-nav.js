/* Arcade TV: spatial focus navigation, including clipped controls in nested scrollers.
 * Installed by the native TV wrapper. It has no network or privileged functions. */
(function(){
 if(window.__arcadeTvNavigate)return;
 const SELECTOR='button,a[href],input:not([type="hidden"]),select,textarea,summary,[role="button"],[tabindex],[contenteditable="true"]';
 const MODALS='[role="dialog"],[aria-modal="true"],dialog[open],.modal:not([hidden])';
 const DIR={up:[0,-1],down:[0,1],left:[-1,0],right:[1,0]};
 const rect=e=>e.getBoundingClientRect();
 function visible(e){
  if(!e||!e.isConnected||!e.getClientRects().length||e.closest('[hidden],[inert],[aria-hidden="true"]'))return false;
  for(let p=e;p&&p.nodeType===1;p=p.parentElement){const s=p.ownerDocument.defaultView.getComputedStyle(p);if(s.display==='none'||s.visibility==='hidden'||s.visibility==='collapse')return false;}
  const r=rect(e);return r.width>0&&r.height>0;
 }
 function eligible(e){return visible(e)&&!e.disabled&&!e.matches(':disabled')&&e.getAttribute('aria-disabled')!=='true'&&e.tabIndex>=0;}
 function overlay(doc){
  // Last visible modal in DOM order is normally the active overlay; a focused
  // modal wins where multiple dialogs are open and one owns current focus.
  const list=[...doc.querySelectorAll(MODALS)].filter(visible);
  if(!list.length)return null;
  const modalRoots=list.filter(e=>!list.some(x=>e!==x&&e.contains(x)));
  return modalRoots[modalRoots.length-1]||list[list.length-1];
 }
 function context(w,depth=0){
  const doc=w.document,modal=overlay(doc);if(modal)return {w,doc,scope:modal};
  if(depth<6){
   const f=doc.querySelector('#shellGameFrame');
   if(f&&visible(f)){try{if(f.contentDocument&&f.contentWindow.location.origin===w.location.origin)return context(f.contentWindow,depth+1);}catch(_){}}
   const active=doc.activeElement;
   if(active?.tagName==='IFRAME'&&visible(active)&&!active.closest('#emulatorMount')){
    try{if(active.contentDocument&&active.contentWindow.location.origin===w.location.origin)return context(active.contentWindow,depth+1);}catch(_){}
   }
  }
  return {w,doc,scope:doc.body||doc.documentElement};
 }
 function items(c){return [...c.scope.querySelectorAll(SELECTOR)].filter(eligible);}
 function scrollers(e,scope){
  const out=[];for(let p=e?.parentElement;p;p=p.parentElement){
   const s=p.ownerDocument.defaultView.getComputedStyle(p);
   if((/(auto|scroll)/.test(s.overflowY)&&p.scrollHeight>p.clientHeight+2)||(/(auto|scroll)/.test(s.overflowX)&&p.scrollWidth>p.clientWidth+2))out.push(p);
   if(p===scope)break;
  }return out;
 }
 function installStyle(doc){
  if(doc.getElementById('arcade-tv-focus-style'))return;
  const style=doc.createElement('style');style.id='arcade-tv-focus-style';
  style.textContent='[data-arcade-tv-focus="1"]{outline:3px solid #ffdc56!important;outline-offset:1px!important;box-shadow:0 0 0 2px #141827!important;}';
  (doc.head||doc.documentElement).append(style);
 }
 function focus(c,node){
  if(!node)return false;
  installStyle(c.doc);
  c.doc.querySelectorAll('[data-arcade-tv-focus]').forEach(e=>e.removeAttribute('data-arcade-tv-focus'));
  node.setAttribute('data-arcade-tv-focus','1');node.focus({preventScroll:true});
  // Explicit scrollIntoView is needed even when a page uses overflow:hidden
  // at body level and separate scroll containers for lists and modal bodies.
  node.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'});
  return true;
 }
 function clipped(e,w){
  let r=rect(e),l=Math.max(0,r.left),t=Math.max(0,r.top),rr=Math.min(w.innerWidth,r.right),b=Math.min(w.innerHeight,r.bottom);
  for(let p=e.parentElement;p;p=p.parentElement){
   const s=w.getComputedStyle(p),q=rect(p);
   if(/(hidden|clip|auto|scroll)/.test(s.overflowX)){l=Math.max(l,q.left);rr=Math.min(rr,q.right);}
   if(/(hidden|clip|auto|scroll)/.test(s.overflowY)){t=Math.max(t,q.top);b=Math.min(b,q.bottom);}
  }return rr-l>2&&b-t>2;
 }
 function spatial(list,from,action){
  const [dx,dy]=DIR[action],r=rect(from),cx=(r.left+r.right)/2,cy=(r.top+r.bottom)/2;
  let best=null,score=Infinity;
  for(const node of list){
   if(node===from||node.contains(from)||from.contains(node))continue;
   const q=rect(node),x=(q.left+q.right)/2,y=(q.top+q.bottom)/2,forward=(x-cx)*dx+(y-cy)*dy;
   if(forward<=3)continue;
   const overlap=dy?Math.min(r.right,q.right)-Math.max(r.left,q.left):Math.min(r.bottom,q.bottom)-Math.max(r.top,q.top);
   const perpendicular=dy?Math.abs(x-cx):Math.abs(y-cy);
   const gap=dy?(dy>0?Math.max(0,q.top-r.bottom):Math.max(0,r.top-q.bottom)):(dx>0?Math.max(0,q.left-r.right):Math.max(0,r.left-q.right));
   // Prefer aligned rows/columns; avoid choosing a fixed footer over the
   // next clipped list item in the same scrollable container.
   const value=gap*1.25+forward*.2+perpendicular*(overlap>=0?.18:1.7)+(overlap<0?28:0);
   if(value<score){score=value;best=node;}
  }return best;
 }
 function scroll(c,current,action){
  const [dx,dy]=DIR[action],parents=scrollers(current,c.scope);
  if(!parents.length){for(const p of c.scope.querySelectorAll('.grid,.game-grid,.dialog-body,[data-scroll],.list'))if(visible(p)&&((dy&&p.scrollHeight>p.clientHeight+2)||(dx&&p.scrollWidth>p.clientWidth+2)))parents.push(p);}
  for(const p of [...parents,c.doc.scrollingElement]){
   if(!p)continue;
   const before=[p.scrollLeft,p.scrollTop];
   p.scrollBy({left:dx*Math.max(48,p.clientWidth*.65),top:dy*Math.max(48,p.clientHeight*.65),behavior:'instant'});
   if(p.scrollLeft!==before[0]||p.scrollTop!==before[1])return true;
  }return false;
 }
 function touch(c,e){
  const r=rect(e);let x=(r.left+r.right)/2,y=(r.top+r.bottom)/2,w=c.w;
  while(w!==window){const frame=w.frameElement;if(!frame)break;const q=rect(frame);x=q.left+x*(q.width/Math.max(1,w.innerWidth));y=q.top+y*(q.height/Math.max(1,w.innerHeight));w=w.parent;}
  return {tap:true,x:Math.min(.999,Math.max(.001,x/window.innerWidth)),y:Math.min(.999,Math.max(.001,y/window.innerHeight))};
 }
 function navigate(action,fromGamepad=false){
  let c;try{c=context(window);}catch(_){return {handled:false};}
  const list=items(c);if(!list.length)return {handled:DIR[action]?scroll(c,c.scope,action):false};
  let current=c.doc.activeElement;
  if(!list.includes(current)){
   const marked=c.scope.querySelector('[data-arcade-tv-focus="1"]');
   current=list.includes(marked)?marked:null;
  }
  if(!current){current=list.find(e=>clipped(e,c.w))||list[0];focus(c,current);if(action==='accept')return {handled:true};}
  if(action==='accept'){
   if(current.matches('select,input:not([type="checkbox"]):not([type="radio"]):not([type="button"]):not([type="submit"]),textarea,[contenteditable="true"]')){
    focus(c,current);
    // Physical WebView tap opens the Android keyboard / native select dialog.
    // The browser gamepad adapter instead handles select change itself.
    if(fromGamepad&&current.tagName==='SELECT'){return {handled:false};}
    return {...touch(c,current),handled:!fromGamepad};
   }
   current.click();return {handled:true};
  }
  if(!DIR[action])return {handled:false};
  if(fromGamepad&&current.matches('select,input[type="range"]')&&(action==='left'||action==='right'))return {handled:false};
  const parent=scrollers(current,c.scope)[0];
  // First search the current scroller, including below/above the viewport.
  // Do not strand users at the bottom row by jumping to a fixed footer.
  let next=parent?spatial(list.filter(e=>parent.contains(e)),current,action):null;
  if(!next)next=spatial(list,current,action);
  if(next){focus(c,next);return {handled:true};}
  if(scroll(c,current,action))return {handled:true};
  // Degenerate screen layouts: still allow vertical sequential navigation.
  // No wrap at ends, so a held D-pad cannot unexpectedly loop to the top.
  if(action==='up'||action==='down'){
   const ix=list.indexOf(current)+(action==='down'?1:-1);
   if(ix>=0&&ix<list.length){focus(c,list[ix]);return {handled:true};}
  }
  return {handled:false};
 }
 Object.defineProperty(window,'__arcadeTvNavigate',{value:navigate,configurable:true});
})();
