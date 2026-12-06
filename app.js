"use strict";
const cfg = window.EV_CONFIG || {};
const el = id => document.getElementById(id);
const MAX_AGE_MS=12000,history=[], MAX_POINTS=40;
let latest=null, fetchedAt=0;
const validUrl = typeof cfg.databaseURL==="string" && /^https:\/\/[a-z0-9.-]+\.(?:firebasedatabase\.app|firebaseio\.com)\/?$/i.test(cfg.databaseURL);
const url = validUrl ? cfg.databaseURL.replace(/\/$/,"") + "/stations/EV-001/latest.json" : null;
function setConnection(label,state){el("connection").textContent=label;el("connectionDot").className="dot "+state;}
function num(value,digits){const n=Number(value);return Number.isFinite(n)?n.toFixed(digits):"—";}
function showData(d){
  el("temperature").textContent=num(d.temperature,2);el("voltage").textContent=num(d.voltage,2);
  el("current").textContent=num(d.current,2);el("power").textContent=num(d.power,2);
  for(const [id,v] of [["hardware",d.status],["ai",d.aiStatus]]){const t=String(v||"UNKNOWN").toUpperCase();el(id).textContent=t;el(id).className="status "+(t==="NORMAL"?"normal":t==="ABNORMAL"?"abnormal":"");}
  el("source").textContent="JAVA / RMI";el("updated").textContent="Last sensor update: "+new Date(d.timestamp).toLocaleString();
  if(!history.length||history[history.length-1].t!==d.timestamp){history.push({t:d.timestamp,v:Number(d.temperature)});if(history.length>MAX_POINTS)history.shift();draw();}
}
function refreshAge(){
  if(!latest)return;
  const age=Date.now()-Number(latest.timestamp);
  el("age").textContent=age>=0?Math.floor(age/1000)+"s ago":"CLOCK MISMATCH";
  const fresh=Number.isFinite(age)&&age>=0&&age<MAX_AGE_MS&&(Date.now()-fetchedAt)<MAX_AGE_MS;
  const fault=latest.status==="ABNORMAL"||latest.aiStatus==="ABNORMAL";
  setConnection(fresh?(fault?"LIVE · FAULT":"LIVE · HEALTHY"):"OFFLINE / STALE",fresh?"online":"offline");
  const a=el("alert");a.className="alert "+(!fresh?"muted":fault?"abnormal":"");
  a.textContent=!fresh?"No fresh live data. Check the Java publisher and internet connection.":fault?"⚠ ANOMALY DETECTED — check the local Java dashboard and hardware.":"✓ No anomaly detected in latest live readings.";
}
async function poll(){
  if(!url){setConnection("CONFIGURATION REQUIRED","offline");return;}
  try{
    const response=await fetch(url+"?t="+Date.now(),{cache:"no-store"});
    if(!response.ok)throw new Error("Firebase HTTP "+response.status);
    const d=await response.json();
    if(!d||typeof d!=="object"||!Number.isFinite(Number(d.timestamp)))throw new Error("No published readings found yet");
    for(const k of ["temperature","voltage","current","power"])if(!Number.isFinite(Number(d[k])))throw new Error("Invalid sensor data");
    latest=d;fetchedAt=Date.now();el("notice").textContent="";showData(d);
  }catch(err){el("notice").textContent="Cloud data unavailable: "+err.message;setConnection("CLOUD UNAVAILABLE","offline");}
  refreshAge();
}
function draw(){
  const canvas=el("trend"),ctx=canvas.getContext("2d");if(!ctx)return;const dpr=window.devicePixelRatio||1;
  const width=Math.max(250,canvas.clientWidth),height=Math.max(170,canvas.clientHeight);
  canvas.width=Math.round(width*dpr);canvas.height=Math.round(height*dpr);ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,width,height);
  const a=history.filter(x=>Number.isFinite(x.v));if(!a.length)return;
  const min=Math.min(...a.map(x=>x.v))-1,max=Math.max(...a.map(x=>x.v))+1;
  const left=48,right=15,top=18,bottom=28,w=width-left-right,h=height-top-bottom;
  ctx.font="11px system-ui";ctx.strokeStyle="#2a3b50";ctx.fillStyle="#8da5be";ctx.lineWidth=1;
  for(let i=0;i<5;i++){const y=top+h*i/4;ctx.beginPath();ctx.moveTo(left,y);ctx.lineTo(width-right,y);ctx.stroke();ctx.fillText((max-(max-min)*i/4).toFixed(1)+"°",4,y+4);}
  ctx.strokeStyle="#4ade80";ctx.lineWidth=2.7;ctx.beginPath();
  a.forEach((p,i)=>{const x=left+(a.length===1?.5:i/(a.length-1))*w,y=top+h*(max-p.v)/(max-min);if(i===0)ctx.moveTo(x,y);else ctx.lineTo(x,y);});
  ctx.stroke();const end=a[a.length-1];const ey=top+h*(max-end.v)/(max-min);ctx.beginPath();ctx.arc(left+w,ey,3.5,0,Math.PI*2);if(a.length>1)ctx.fill();el("chartHint").textContent=a.length+" recorded updates this browser session · "+new Date(end.t).toLocaleTimeString();
}
window.addEventListener("resize",draw);poll();setInterval(poll,3000);setInterval(refreshAge,1000);
