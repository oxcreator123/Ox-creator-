/* Apps, home screen, settings, window manager */
(function(){const {h,$}=V,L=$('#layers');
V.APPS=[
{id:'phone',n:'Phone',i:'📞'},{id:'messages',n:'Messages',i:'💬'},{id:'camera',n:'Camera',i:'📷',show:camShow,hide:camHide,render:camera},
{id:'photos',n:'Photos',i:'🌄'},{id:'settings',n:'Settings',i:'⚙️',render:settings,back:()=>V._setBack&&V._setBack()},
{id:'music',n:'Music',i:'🎵'},{id:'browser',n:'Browser',i:'🌐'},{id:'weather',n:'Weather',i:'🌤️'},
{id:'screenshot',n:'Screenshot',i:'📸',render:screenshotPage},
{id:'notes',n:'Notes',i:'📝',render:notes},{id:'calc',n:'Calculator',i:'🧮',render:calc},
{id:'clock',n:'Clock',i:'⏰'},{id:'maps',n:'Maps',i:'🗺️'}];
V.APPS.find(a=>a.id==='calc').alias='calculator';
const find=id=>V.APPS.find(a=>a.id===id||a.alias===id);
/* ---------- Home ---------- */
const home=h('section','home'),pages=h('div','pages'),dock=h('div','dock glass'),dots=h('div','dots','<i class="on"></i><i></i>');
const p1=h('div','page'),p2=h('div','page');
p1.innerHTML=`<div class="widgets"><div class="wgt glass bubble"><b>Theni</b><div>Clear</div><div class="tmp">22°</div></div>
<div class="wgt glass bubble"><b id="wd"></b><div class="cal" id="cal"></div></div></div>`;
const g1=h('div','grid'),g2=h('div','grid');p1.append(g1);p2.append(g2);
const icon=a=>{const e=h('div','app',`<div class="icon glass bubble">${a.i}</div>${a.n}`);e.onclick=()=>V.open(a.id,e.firstChild);return e};
V.APPS.slice(0,8).forEach(a=>g1.append(icon(a)));V.APPS.slice(8).forEach(a=>g2.append(icon(a)));
['phone','messages','browser','camera'].forEach(id=>{const a=find(id),e=h('div','icon bubble glass',a.i);e.onclick=()=>V.open(id,e);dock.append(e)});
pages.append(p1,p2);pages.onscroll=()=>{const i=Math.round(pages.scrollLeft/pages.clientWidth);[...dots.children].forEach((d,k)=>d.classList.toggle('on',k===i))};
home.append(pages,dots,dock);
const appLayer=h('div','apps');L.append(home,appLayer);
(function cal(){const n=new Date(),y=n.getFullYear(),m=n.getMonth(),first=new Date(y,m,1).getDay(),days=new Date(y,m+1,0).getDate();
$('#wd').textContent=n.toLocaleDateString('en-US',{month:'long'});let s='SMTWTFS'.split('').map(d=>`<span style="opacity:.5">${d}</span>`).join('');
for(let i=0;i<first;i++)s+='<span></span>';for(let d=1;d<=days;d++)s+=`<span class="${d===n.getDate()?'td':''}">${d}</span>`;$('#cal').innerHTML=s})();
/* ---------- Window manager ---------- */
const wins={};V.current=null;
const rectIn=el=>{const r=el.getBoundingClientRect(),p=$('#phone').getBoundingClientRect();return{left:r.left-p.left+'px',top:r.top-p.top+'px',width:r.width+'px',height:r.height+'px',borderRadius:'30px',opacity:.35}};
const EASE='cubic-bezier(.2,.9,.25,1)';
V.open=(id,src,fromSwitcher)=>{const a=find(id);if(!a)return;id=a.id;if(V.current&&V.current!==id)hide(V.current,true);
 let w=wins[id];if(!w){w=wins[id]=h('div','win');const b=h('div','body');b.append(a.render?a.render():placeholder(a));w.append(b);appLayer.append(w)}
 V.running=V.running.filter(x=>x!==id);V.running.push(id);V.current=id;
 const from=src?rectIn(src):{left:'50%',top:'50%',width:'0px',height:'0px',borderRadius:'40px',opacity:0};w._src=src;
 w.style.display='block';w.animate([from,{left:'0px',top:'0px',width:'100%',height:'100%',borderRadius:'0px',opacity:1}],{duration:fromSwitcher?300:440,easing:EASE});
 home.classList.add('back');a.show&&a.show(w);V.haptic(8)};
function hide(id,quick){const w=wins[id];if(!w)return;const a=find(id);a.hide&&a.hide(w);
 const to=w._src&&document.contains(w._src)?rectIn(w._src):{left:'50%',top:'50%',width:'0px',height:'0px',borderRadius:'40px',opacity:0};
 const an=w.animate([{left:'0px',top:'0px',width:'100%',height:'100%',borderRadius:'0px',opacity:1},to],{duration:quick?200:360,easing:EASE,fill:'forwards'});
 an.onfinish=()=>{w.style.display='none';an.cancel()}}
V.home=()=>{V.closeCC();V.switcherOpen()&&V.closeSwitcher();if(V.current){hide(V.current);V.current=null}home.classList.remove('back')};
V.kill=id=>{const w=wins[id];if(!w)return;find(id).hide&&find(id).hide(w);w.remove();delete wins[id];V.running=V.running.filter(x=>x!==id);if(V.current===id){V.current=null;home.classList.remove('back')}};
V.back=()=>{if(V.ccOpen)return V.closeCC();if(V.switcherOpen())return V.closeSwitcher();if(V.current){const a=find(V.current);if(a.back&&a.back()===true)return;V.home()}};
function placeholder(a){return h('div','center',`<div class="icon glass bubble">${a.i}</div><h2>${a.n}</h2><p>Prototype app.<br>Connect it to a native Android app<br>through the VesperNative bridge.</p>`)}
/* ---------- Settings ---------- */
function sw(key,def,cb){const s=h('div','sw'+(V.get(key,def)?' on':''));s.onclick=e=>{e.stopPropagation();const v=!V.get(key,def);V.set(key,v);s.classList.toggle('on',v);cb&&cb(v);V.haptic()};return s}
function row(i,t,sub,right,fn){const r=h('div','row',`<span style="font-size:22px">${i}</span><div class="grow">${t}<small>${sub||''}</small></div>`);right?r.append(right):fn&&r.append(h('span','chev','›'));if(fn)r.onclick=fn;return r}
V.ui={row,sw,h};
function settings(){const root=h('div','');let stack=[];
 const show=(title,build)=>{root.innerHTML='';if(stack.length)root.append(Object.assign(h('div','back-btn','‹ Settings'),{onclick:()=>V._setBack()}));root.append(h('h1','t',title));build(root)};
 const push=(t,b)=>{stack.push([t,b]);show(t,b)};
 V._setBack=()=>{if(!stack.length)return false;stack.pop();root.innerHTML='';stack.length?show(...stack[stack.length-1]):main();return true};
 const main=()=>{root.innerHTML='<h1 class="t">Settings</h1>';
  root.append(row('📱','Vesper device','Vesper OS 1.0 launcher'));
  [['📶','Wi-Fi','Simulated',wifi],['🔵','Bluetooth','Simulated',bt],['🔋','Battery','Live level',battery],['🎨','Display & Appearance','Brightness, accent, glass',display],['🔔','Notifications','',notif],['🔒','Privacy & Security','Permissions',privacy],['🛡️','Security & App Review','Real checks on installed apps',r=>V.secPage?V.secPage(r):r.append(h('p','note','Available inside the launcher app.'))],['📲','Device & Battery','Read from Android',r=>V.devPage?V.devPage(r):r.append(h('p','note','Available inside the launcher app.'))],['🧩','Applications','Hidden apps, notification access',r=>V.appsPage?V.appsPage(r):r.append(h('p','note','Available inside the launcher app.'))],['ℹ️','About Vesper OS','',about]].forEach(([i,t,s,b])=>root.append(row(i,t,s,null,()=>push(t,b))))};
 const wifi=r=>{r.append(row('📶','Wi-Fi','Simulated toggle',sw('cc.wifi',true)));['Home-5G','Vesper Guest','Cafe Mesh'].forEach(n=>r.append(row('🛜',n,'Sample network')));r.append(h('p','note','Wi-Fi control needs the native Android layer. Nothing here changes your real Wi-Fi.'))};
 const bt=r=>{r.append(row('🔵','Bluetooth','Simulated toggle',sw('cc.bt',true)));r.append(h('p','note','Simulated. Use the button in About to open real Android settings.'))};
 const battery=r=>{const b=V.battery,p=Math.round(b.level*100);r.append(row('🔋',p+'%',b.charging?'Charging':'On battery'));r.append(h('p','note','Read from your device when the browser or WebView exposes it.'))};
 const display=r=>{r.append(h('p','',''));const br=h('input');br.type='range';br.min=.2;br.max=1;br.step=.01;br.value=V.get('bright',.85);br.oninput=()=>V.set('bright',+br.value);
  const gl=h('input');gl.type='range';gl.min=8;gl.max=48;gl.value=V.get('blurpx',26);gl.oninput=()=>{V.set('blurpx',+gl.value);V.blur(gl.value)};
  r.append(h('b','','In-app brightness'),br,h('b','','Glass blur'),gl,h('b','','Accent'));const s=h('div','swatches');
  ['#5b9bff','#8a5bff','#17c3b2','#ff6b8b','#ffb020'].forEach(c=>{const x=h('b');x.style.background=c;x.onclick=()=>{V.set('accent',c);V.accent(c)};s.append(x)});r.append(s);
  r.append(h('p','note','Brightness dims the Vesper interface only; it does not change the phone backlight.'))};
 const notif=r=>{r.append(row('🔔','Allow notifications','',sw('notif',true)));r.append(row('🌙','Focus','Silences banners',sw('cc.focus',false)))};
 const privacy=r=>{['camera','microphone','geolocation'].forEach(n=>{const x=row('🔐',n,'checking…');r.append(x);navigator.permissions&&navigator.permissions.query({name:n}).then(p=>x.querySelector('small').textContent=p.state).catch(()=>x.querySelector('small').textContent='unavailable')});
  const b=row('🛡️','Open Android system settings',V.native.available?'Real action':'Only works inside the launcher app',null,()=>V.native.call('openSystemSettings'));r.append(b)};
 const about=r=>{[['Vesper OS','1.0 launcher'],['Native bridge',V.native.available?'Connected':'Not connected (browser mode)'],['Runtime',navigator.userAgent.slice(0,60)+'…']].forEach(([t,s])=>r.append(row('•',t,s)))};
 main();return root}
/* ---------- Notes / Calculator / Camera ---------- */
function screenshotPage(){const w=h('div','');w.append(h('h1','t','Screenshot'));w.append(h('div','center','<div class="icon glass bubble">📸</div><h2>Capture Vesper</h2><p>Captures the Vesper launcher screen only.<br>Android protects other apps and banking screens.</p>'));const b=h('button','chip','Capture screenshot');b.style.width='100%';b.onclick=()=>{if(V.native.available){V.native.call('captureScreenshot');V.toast('Capturing screen…')}else V.toast('Open Vesper in the Android app to capture screenshots')};w.append(b);return w}
function notes(){const w=h('div','','<h1 class="t">Notes</h1>'),t=h('textarea');t.placeholder='Start typing…';t.value=V.get('note','');t.oninput=()=>V.set('note',t.value);w.append(t);return w}
function calc(){const w=h('div','calc'),out=h('div','out','0');w.append(out);let e='';
 ('["AC","±","%","÷","7","8","9","×","4","5","6","−","1","2","3","+","0",".","⌫","="]').forEach(k=>{const b=h('button',/[÷×−+=]/.test(k)?'op':/AC|±|%/.test(k)?'fn':'',k);
  b.onclick=()=>{V.haptic(6);if(k==='AC')e='';else if(k==='⌫')e=e.slice(0,-1);else if(k==='±')e=e.startsWith('-')?e.slice(1):'-'+e;
   else if(k==='='){try{const s=e.replace(/÷/g,'/').replace(/×/g,'*').replace(/−/g,'-').replace(/%/g,'/100');if(/^[\d+\-*/.() ]+$/.test(s))e=String(+Function('return '+s)().toFixed(10)/1)}catch(x){e='Error'}}
   else e+=k;out.textContent=e||'0'};w.append(b)});return w}
let stream;function camera(){const w=h('div','');w.style.cssText='height:100%';w.innerHTML='<video autoplay playsinline muted></video>';return w}
function camShow(w){const v=w.querySelector('video');navigator.mediaDevices&&navigator.mediaDevices.getUserMedia({video:{facingMode:'environment'}}).then(s=>{stream=s;v.srcObject=s}).catch(()=>{v.replaceWith(h('div','center','<h2>Camera unavailable</h2><p>Allow camera access to use it.</p>'))})}
function camHide(){stream&&stream.getTracks().forEach(t=>t.stop());stream=null}
/* Android hardware back button hook (called by the native launcher) */
window.Vesper={back:()=>V.back(),home:()=>V.home()};
document.addEventListener('keydown',e=>{if(e.key==='Escape')V.back()});
})();
