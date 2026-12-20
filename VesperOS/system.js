/* System UI: status bar, lock screen, notifications, Control Center, multitasking */
(function(){const {h,$}=V,L=$('#layers');
V.locked=true;V.notifs=[];V.running=[];
const status=h('div','status',`<span id="st-time"></span><span class="st-r"><span>5G</span><span class="bat" id="st-bat"><i></i></span><b id="st-pct"></b></span>`);
const lock=h('section','lock',`<div class="dt"></div><div class="clk big"></div><div class="notifs" id="lk-n"></div>
<button class="round l bubble glass" id="torch">🔦</button><button class="round r bubble glass" id="lcam">📷</button><div class="hint">Swipe up to unlock</div>`);
const banner=h('div','banner glass');const cc=h('section','cc');const sw=h('section','sw-wrap');
L.append(cc,sw,banner,lock,status);
function tick(){const n=new Date(),t=n.toLocaleTimeString([],{hour:'2-digit',minute:'2-digit',hour12:false});
$('#st-time').textContent=t;document.querySelectorAll('.clk').forEach(e=>e.textContent=t);
document.querySelectorAll('.dt').forEach(e=>e.textContent=n.toLocaleDateString('en-US',{weekday:'long',month:'long',day:'numeric'}))}
V.tick=tick;tick();setInterval(tick,1000);
/* Battery: real values where the browser/WebView exposes them */
V.battery={level:1,charging:false};
if(navigator.getBattery)navigator.getBattery().then(b=>{const u=()=>{V.battery={level:b.level,charging:b.charging};$('#st-pct').textContent=Math.round(b.level*100)+'%'+(b.charging?'⚡':'');$('#st-bat i').style.width=b.level*100+'%'};u();b.onlevelchange=b.onchargingchange=u});
/* Lock / unlock */
let y0=null;
lock.addEventListener('pointerdown',e=>{y0=e.clientY});
lock.addEventListener('pointerup',e=>{if(y0===null)return;const d=y0-e.clientY;if(!e.target.closest('button,.notif')&&(d>60||Math.abs(d)<8))V.unlock();y0=null});
V.unlock=()=>{if(!V.locked)return;V.locked=false;lock.classList.add('up');V.haptic(15);
 if(!V.native.available&&!V.get('welcomed',0)){V.set('welcomed',1);setTimeout(()=>V.notify({app:'settings',icon:'🔒',title:'Vesper is protecting you',body:'Swipe down from the top to open Control Center.'}),2500)}};
V.lockNow=()=>{V.closeCC();V.home&&V.home();V.locked=true;lock.classList.remove('up')};
$('#torch').onclick=e=>{e.currentTarget.classList.toggle('on');V.haptic()};
$('#lcam').onclick=()=>{V.unlock();setTimeout(()=>V.open('camera'),350)};
/* Notifications */
V.notify=n=>{if(V.get('notif',true)===false)return;V.notifs.unshift(n);
 const el=h('div','notif glass',`<div class="ni">${n.icon}</div><div><b>${n.title}</b><span>${n.body}</span></div>`);
 el.onclick=()=>{V.unlock();setTimeout(()=>V.open(n.app),300)};$('#lk-n').prepend(el);
 if(!V.locked&&!V.get('cc.focus',false)){banner.innerHTML=`<div class="ni">${n.icon}</div><div><b>${n.title}</b><span>${n.body}</span></div>`;
  banner.onclick=()=>{banner.classList.remove('show');V.open(n.app)};banner.classList.add('show');V.haptic([10,40,10]);clearTimeout(banner._t);banner._t=setTimeout(()=>banner.classList.remove('show'),4000)}};
if(!V.native.available){V.notify({app:'messages',icon:'💬',title:'Messages',body:'Welcome to Vesper OS.'});
V.notify({app:'weather',icon:'🌤️',title:'Weather',body:'Clear skies this evening, 22°.'})}
/* Control Center (toggles are simulated; brightness dimmer + battery are real) */
function pill(key,icon,def){const p=h('div','pill glass',`<div class="fill"></div><span>${icon}</span>`),f=p.firstChild,
 set=v=>f.style.height=v*100+'%';set(V.get(key,def));
 const mv=e=>{const r=p.getBoundingClientRect(),v=Math.min(1,Math.max(0,1-(e.clientY-r.top)/r.height));set(v);V.set(key,v)};
 p.onpointerdown=e=>{p.setPointerCapture(e.pointerId);mv(e);p.onpointermove=mv};p.onpointerup=()=>p.onpointermove=null;return p}
V.ccOpen=false;
V.banner=banner;
function renderCC(){if(V.nativeCC)return V.nativeCC(cc,V.lockNow);cc.innerHTML='';
 const top=h('div','cc-top',`<span>Simulated toggles</span><button>⏻</button>`);top.lastChild.onclick=V.lockNow;
 const T=(k,i,d=false)=>{const b=h('button','tb'+(V.get('cc.'+k,d)?' on':''),i);b.onclick=()=>{V.set('cc.'+k,!V.get('cc.'+k,d));b.classList.toggle('on');V.haptic()};return b};
 const conn=h('div','conn glass');conn.append(T('air','✈️'),T('cell','📶',true),T('wifi','🛜',true),T('bt','ᛒ',true));
 let playing=V.get('play',false);
 const media=h('div','media glass',`<div><small>Now playing</small><br><b>Backseat Driver</b><br><small>Kane Brown</small></div><div class="ctl"><span>⏮</span><span id="pp">${playing?'⏸':'▶'}</span><span>⏭</span></div>`);
 media.querySelector('#pp').onclick=e=>{playing=!playing;V.set('play',playing);e.target.textContent=playing?'⏸':'▶'};
 const grid=h('div','cc-grid');grid.append(conn,media);
 const mid=h('div','pills');const left=h('div','',''),
 chips=h('div','mini');left.style.cssText='flex:1;display:flex;flex-direction:column;gap:12px';
 const rot=T('rot','🔒'),f=h('button','chip'+(V.get('cc.focus',false)?' on':''),'🌙 Focus');f.onclick=()=>{V.set('cc.focus',!V.get('cc.focus',false));f.classList.toggle('on')};
 const r=h('div','chiprow');r.append(rot,T('bell','🔔',true));left.append(r,f);
 mid.append(left,pill('bright','☀️',.85),pill('vol','🔊',.6));
 const mini=h('div','chiprow');[['🔦','torch'],['⏱','clock'],['🧮','calc'],['📷','camera']].forEach(([i,id])=>{const b=h('button','tb glass bubble',i);b.onclick=()=>{V.closeCC();setTimeout(()=>V.open(id==='torch'?'camera':id),250)};mini.append(b)});
 cc.append(top,grid,h('div','',''),mid,mini);cc.children[2].style.height='12px'}
V.openCC=()=>{if(V.locked)return;renderCC();cc.classList.add('open');V.ccOpen=true;V.haptic()};
V.closeCC=()=>{cc.classList.remove('open');V.ccOpen=false};
let sy=null;
status.addEventListener('pointerdown',e=>{sy=e.clientY});
status.addEventListener('pointerup',e=>{if(sy!==null&&(e.clientY-sy>25||Math.abs(e.clientY-sy)<6))V.openCC();sy=null});
let cy=null;cc.addEventListener('pointerdown',e=>{cy=e.clientY});
cc.addEventListener('pointerup',e=>{if(cy!==null&&(cy-e.clientY>60||e.target===cc&&Math.abs(cy-e.clientY)<6))V.closeCC();cy=null});
/* Multitasking switcher */
V.openSwitcher=()=>{if(V.locked)return;sw.innerHTML='';sw.style.display='flex';V.haptic(20);
 const cards=h('div','cards');
 if(!V.running.length)cards.append(h('div','empty','No recent apps'));
 V.running.slice().reverse().forEach(id=>{const a=V.APPS.find(x=>x.id===id),c=h('div','card glass',`<div class="icon glass bubble">${a.i}</div><b>${a.n}</b><button>✕</button>`);
  c.querySelector('button').onclick=e=>{e.stopPropagation();c.style.transform='translateY(-120%)';c.style.opacity=0;setTimeout(()=>{V.kill(id);c.remove()},300)};
  c.onclick=()=>{V.closeSwitcher();V.open(id,null,true)};cards.append(c)});
 sw.append(cards);requestAnimationFrame(()=>sw.classList.add('open'))};
V.closeSwitcher=()=>{sw.classList.remove('open');setTimeout(()=>sw.style.display='none',300)};
sw.onclick=e=>{if(e.target===sw||e.target.classList.contains('cards'))V.closeSwitcher()};
V.switcherOpen=()=>sw.classList.contains('open');
/* Home indicator: tap = home, swipe up = home, hold = multitasking */
const ind=$('#indicator');let iy=null,held=false,ht;
ind.addEventListener('pointerdown',e=>{iy=e.clientY;held=false;ht=setTimeout(()=>{held=true;V.openSwitcher()},550)});
ind.addEventListener('pointerup',e=>{clearTimeout(ht);if(held||iy===null)return;if(V.locked)return;
 if(V.switcherOpen())V.closeSwitcher();else if(V.ccOpen)V.closeCC();else V.home();iy=null});
})();
