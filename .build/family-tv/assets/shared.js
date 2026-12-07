(function(){
"use strict";
const actions={ArrowUp:"up",ArrowDown:"down",ArrowLeft:"left",ArrowRight:"right",Enter:"ok",Escape:"back"};
let cursor=false,x=0,y=0,marker=null,last="None",lastPad="",lastTime=0,held="",raf=0;
function nodes(){const scope=document.querySelector("dialog[open]")||document;return [...scope.querySelectorAll("button:not(:disabled),input:not(:disabled),select:not(:disabled),a[href],[tabindex='0']")].filter(e=>e.getClientRects().length&&getComputedStyle(e).visibility!=="hidden"&&!e.closest("[hidden]"));}
function focus(e){if(!e)return;e.focus({preventScroll:true});e.scrollIntoView({block:"nearest",inline:"nearest"});}
function center(e){const r=e.getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+r.height/2};}
function navigate(dir){const list=nodes();if(!list.length)return;const cur=document.activeElement;if(!list.includes(cur)){focus(list[0]);return;}const a=center(cur);let winner=null,best=Infinity;for(const n of list){if(n===cur)continue;const b=center(n),dx=b.x-a.x,dy=b.y-a.y;const main=dir==="left"?-dx:dir==="right"?dx:dir==="up"?-dy:dy,cross=dir==="left"||dir==="right"?Math.abs(dy):Math.abs(dx);if(main<=2)continue;const score=main+cross*2.3+cross*cross/Math.max(main,1);if(score<best){best=score;winner=n;}}if(winner)focus(winner);}
function toggle(){cursor=!cursor;if(cursor){x=innerWidth/2;y=innerHeight/2;marker=document.createElement("div");marker.className="cursor";document.body.append(marker);draw();}else{marker?.remove();marker=null;focus(nodes()[0]);}document.querySelectorAll("[data-cursor]").forEach(b=>b.textContent=cursor?"Focus mode":"Cursor mode");}
function draw(){if(marker){marker.style.left=x+"px";marker.style.top=y+"px";}}
function input(a){last=a;const d=document.getElementById("diagnostic-last");if(d)d.textContent=last;
if(a==="cursor"){toggle();return;}if(a==="back"){const dialog=document.querySelector("dialog[open]");if(dialog){dialog.close();return;}if(cursor){toggle();return;}document.dispatchEvent(new Event("tvback"));return;}
if(cursor){if(a==="ok"){const el=document.elementFromPoint(x,y);const control=el?.closest("button,input,a,select,[tabindex]");if(control){control.focus();if(!["INPUT","SELECT"].includes(control.tagName))control.click();}return;}if(a==="left")x-=36;if(a==="right")x+=36;if(a==="up")y-=36;if(a==="down")y+=36;x=Math.max(2,Math.min(innerWidth-2,x));y=Math.max(2,Math.min(innerHeight-2,y));draw();return;}
if(a==="ok"){const active=document.activeElement;if(!nodes().includes(active)){focus(nodes()[0]);return;}if(active.tagName!=="INPUT"&&active.tagName!=="SELECT")active.click();return;}
navigate(a);}
window.TV={input,focusFirst:()=>focus(nodes()[0]),toggleCursor:toggle};
document.addEventListener("keydown",e=>{if(["INPUT","TEXTAREA","SELECT"].includes(e.target.tagName)&&e.key!=="Escape")return;const a=actions[e.key];if(a){e.preventDefault();input(a);}});
function poll(t){if(!document.hidden){for(const p of navigator.getGamepads?.()||[]){if(!p)continue;let a=p.buttons[12]?.pressed?"up":p.buttons[13]?.pressed?"down":p.buttons[14]?.pressed?"left":p.buttons[15]?.pressed?"right":p.buttons[0]?.pressed?"ok":p.buttons[1]?.pressed?"back":p.buttons[8]?.pressed?"cursor":Math.abs(p.axes[0]||0)>.65?(p.axes[0]<0?"left":"right"):Math.abs(p.axes[1]||0)>.65?(p.axes[1]<0?"up":"down"):"";if(a&&(a!==held||(["up","down","left","right"].includes(a)&&t-lastTime>180))){input(a);lastTime=t;lastPad=p.id;}held=a;break;}}raf=requestAnimationFrame(poll);}
if(!window.NATIVE_TV)raf=requestAnimationFrame(poll);
document.addEventListener("DOMContentLoaded",()=>{document.querySelectorAll("[data-cursor]").forEach(b=>b.onclick=toggle);document.querySelectorAll("[data-help]").forEach(b=>b.onclick=()=>{const dialog=document.getElementById("tv-help");dialog.showModal();focus(dialog.querySelector("button"));});document.getElementById("tv-close")?.addEventListener("click",()=>document.getElementById("tv-help").close());focus(nodes()[0]);});
})();