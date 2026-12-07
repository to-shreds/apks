(function(root){
"use strict";
const trivia=[
["Which planet is closest to the Sun?",["Earth","Mercury","Mars","Venus"],1],
["How many legs does a spider have?",["Six","Eight","Ten","Four"],1],
["Which animal is a mammal?",["Shark","Frog","Dolphin","Octopus"],2],
["What do plants use to make food?",["Moonlight","Sunlight","Sand","Sound"],1],
["Which is the largest ocean?",["Atlantic","Indian","Arctic","Pacific"],3],
["What is water called when it becomes a solid?",["Steam","Ice","Fog","Rain"],1],
["Which part of a plant usually absorbs water?",["Flower","Leaf","Roots","Fruit"],2],
["How many sides does a hexagon have?",["Five","Six","Seven","Eight"],1],
["What is the main gas in Earth's atmosphere?",["Oxygen","Nitrogen","Helium","Carbon dioxide"],1],
["Which organ pumps blood?",["Lungs","Brain","Heart","Stomach"],2],
["Which of these is a renewable energy source?",["Coal","Oil","Wind","Natural gas"],2],
["Which force pulls objects toward Earth?",["Gravity","Friction","Magnetism","Sound"],0],
["What is a group of stars making a recognizable pattern called?",["A comet","A constellation","A planet","An eclipse"],1],
["Which instrument measures temperature?",["Compass","Scale","Thermometer","Ruler"],2],
["Which animal lays eggs?",["Dog","Cat","Penguin","Dolphin"],2],
["Which is the smallest prime number?",["One","Two","Three","Zero"],1]
];
const words=["TIGER","OCEAN","ROBOT","PIZZA","PLANET","MUSIC","CASTLE","GUITAR","PUZZLE","BANANA","JUNGLE","ROCKET","FLOWER","PENCIL","DRAGON","TURTLE"];
function shuffle(a,rng=Math.random){const b=[...a];for(let i=b.length-1;i>0;i--){const j=Math.floor(rng()*(i+1));[b[i],b[j]]=[b[j],b[i]];}return b;}
function question(mode,difficulty=1,rng=Math.random,used=[]){
let prompt,correct,choices,preview=null,source=null;
if(mode==="math"){const n=difficulty===0?5:difficulty===1?12:24,a=1+Math.floor(rng()*n),b=1+Math.floor(rng()*n),op=difficulty===2&&rng()<.5?"×":"+";correct=String(op==="×"?a*b:a+b);prompt="What is "+a+" "+op+" "+b+"?";const value=Number(correct);const candidates=[-3,-2,-1,1,2,3].map(d=>value+d).filter(v=>v>=0);choices=[correct,...shuffle(candidates,rng).slice(0,3).map(String)];}
else if(mode==="word"){const word=words[Math.floor(rng()*words.length)];let mixed=shuffle([...word],rng).join("");if(mixed===word)mixed=word.slice(1)+word[0];prompt="Unscramble: "+mixed;correct=word;choices=[word,...shuffle(words.filter(w=>w!==word),rng).slice(0,3)];}
else if(mode==="memory"){const symbols=["●","▲","■","★","◆","♥"];const sequence=Array.from({length:3+difficulty},()=>symbols[Math.floor(rng()*symbols.length)]);const i=Math.floor(rng()*sequence.length);preview=sequence.join("   ");prompt="Which shape was in position "+(i+1)+"?";correct=sequence[i];choices=[correct,...shuffle(symbols.filter(s=>s!==correct),rng).slice(0,3)];}
else{const pool=trivia.map((q,i)=>({q,i})).filter(v=>!used.includes(v.i));const v=(pool.length?pool:trivia.map((q,i)=>({q,i})))[Math.floor(rng()*(pool.length||trivia.length))];source=v.i;prompt=v.q[0];choices=v.q[1];correct=choices[v.q[2]];}
choices=shuffle(choices,rng);return {prompt,choices,correct:choices.indexOf(correct),preview,source};}
function scoreRound(players,answers,q){return players.map(p=>({...p,score:p.score+(answers[p.id]===q.correct?1:0)}));}
function projectile(speed,angle,g=9.81){const a=angle*Math.PI/180;const vx=speed*Math.cos(a),vy=speed*Math.sin(a),duration=2*vy/g;return {duration,range:vx*duration,height:vy*vy/(2*g),at:t=>({x:vx*t,y:Math.max(0,vy*t-g*t*t/2)})};}
function orbitStep(s,mu,dt){const r=Math.max(Math.hypot(s.x,s.y),.035),k=-mu/(r*r*r);const vx=s.vx+k*s.x*dt,vy=s.vy+k*s.y*dt;return {x:s.x+vx*dt,y:s.y+vy*dt,vx,vy};}
function circuit(voltage,resistance,closed){return closed?{current:voltage/resistance,power:voltage*voltage/resistance}:{current:0,power:0};}
function buoyancy(density,fluid){return {fraction:Math.min(1,density/fluid),sinks:density>fluid,neutral:density===fluid};}
root.FamilyModels={shuffle,question,scoreRound,projectile,orbitStep,circuit,buoyancy};
})(globalThis);