/* Real Android integration. Does nothing in a plain browser, so browser preview keeps working. */
(function(){if(!V.native.available)return;
const {h,$}=V,N=V.native,L=$('#layers'),J=s=>{try{return JSON.parse(s)}catch(e){return null}};
const icons={},call=(m,...a)=>N.call(m,...a);
V.toast=m=>{const t=h('div','toast glass',m);$('#phone').append(t);setTimeout(()=>t.remove(),2200)};
V.alert=(icon,title,body,fn)=>{const b=V.banner;b.innerHTML=`<div class="ni">${icon}</div><div><b>${title}</b><span>${body}</span></div>`;b.onclick=()=>{b.classList.remove('show');fn&&fn()};b.classList.add('show');V.haptic([10,40,10]);clearTimeout(b._t);b._t=setTimeout(()=>b.classList.remove('show'),5000)};
const img=p=>icons[p]?`<img class="nimg" src="data:image/png;base64,${icons[p]}">`:'🔔';
/* ---------- App drawer ---------- */
let apps=[];const dr=h('section','drawer',`<input id="dq" placeholder="Search apps" autocomplete="off"><div id="dl"></div>`);L.append(dr);
const btn=h('div','allapps glass bubble','⠿');$('.home').append(btn);let open=false;
const favs=()=>V.get('favs',[]);
V.onApps=l=>{apps=l;l.forEach(a=>icons[a.pkg]=a.icon);draw()};
function tile(a){const e=h('div','da',`<img src="data:image/png;base64,${a.icon}">${a.pay?'<i>🛡️</i>':''}<span>${a.label}</span>`);
 let t,long=false;e.onpointerdown=()=>{long=false;t=setTimeout(()=>{long=true;sheet(a)},500)};e.onpointerup=e.onpointerleave=()=>clearTimeout(t);
 e.onclick=()=>{if(long)return;if(!call('launch',a.pkg))V.toast('Could not open '+a.label)};return e}
function draw(){const q=$('#dq').value.trim().toLowerCase(),vis=apps.filter(a=>!a.hidden&&(!q||a.label.toLowerCase().includes(q))),box=$('#dl');box.innerHTML='';
 const fv=vis.filter(a=>favs().includes(a.pkg));if(fv.length&&!q){box.append(h('h4','','Favourites'));const g=h('div','dg');fv.forEach(a=>g.append(tile(a)));box.append(g)}
 let cur='',g;vis.forEach(a=>{const c=(a.label[0]||'#').toUpperCase();if(c!==cur){cur=c;box.append(h('h4','',c));g=h('div','dg');box.append(g)}g.append(tile(a))});
 if(!vis.length)box.append(h('p','note','No apps match.'))}
function sheet(a){const s=h('div','sheet'),c=h('div','');s.append(c);const add=(t,f)=>{const b=h('button','',t);b.onclick=()=>{s.remove();f()};c.append(b)};
 const f=favs().includes(a.pkg);V.haptic(15);
 add(f?'Remove from favourites':'Add to favourites',()=>{V.set('favs',f?favs().filter(x=>x!==a.pkg):[...favs(),a.pkg]);draw()});
 add('Hide from launcher',()=>{call('setHidden',a.pkg,true);a.hidden=true;draw();V.toast(a.label+' hidden. Unhide it in Settings > Applications.')});
 add('Review app security',()=>V.showScan(J(call('scanApp',a.pkg))));
 add('App info (Android)',()=>call('appInfo',a.pkg));add('Uninstall (Android asks to confirm)',()=>call('uninstall',a.pkg));add('Cancel',()=>{});
 s.onclick=e=>{if(e.target===s)s.remove()};$('#phone').append(s)}
V.drawer=o=>{open=o;dr.classList.toggle('open',o);if(o){$('#dq').value='';draw()}else $('#dq').blur()};
btn.onclick=()=>V.drawer(true);$('#dq').oninput=draw;
let sy,sx;const hm=$('.home');hm.addEventListener('touchstart',e=>{sy=e.touches[0].clientY;sx=e.touches[0].clientX},{passive:true});
hm.addEventListener('touchend',e=>{const t=e.changedTouches[0];if(sy-t.clientY>80&&Math.abs(sx-t.clientX)<50&&!V.current)V.drawer(true)},{passive:true});
const ob=V.back,oh=V.home;V.back=()=>{if(open)return V.drawer(false);ob()};V.home=()=>{open&&V.drawer(false);oh()};
/* Built-in launcher icons open the phone's real default apps when Android has one. */
const map={phone:'dial',messages:'sms',browser:'browser',photos:'gallery',music:'music',maps:'maps',clock:'clock',calc:'calculator'},oo=V.open;
V.open=(id,...r)=>{if(map[id]&&call('launchDefault',map[id])===true)return;oo(id,...r)};
/* ---------- Control Center: real actions only ---------- */
let torch=false,recording=false;V.onTorch=v=>{torch=v;document.querySelectorAll('[data-t=torch]').forEach(b=>b.classList.toggle('on',v))};
V.onRecording=message=>{const text=String(message||'Recording status updated');recording=text.toLowerCase().includes('active')||text.toLowerCase().includes('started');V.toast(text);document.querySelectorAll('[data-t=record]').forEach(b=>{b.textContent=recording?'⏹ Stop recording':'⏺ Screen recording';b.classList.toggle('on',recording)})};
const panels=[['🛜','Wi-Fi','wifi'],['ᛒ','Bluetooth','bluetooth'],['📶','Mobile data','mobile'],['✈️','Airplane','airplane'],['🔋','Battery saver','battery'],['📍','Location','location'],['📡','Hotspot','hotspot'],['🔄','Rotation','display']];
V.nativeCC=(cc,lock)=>{cc.innerHTML='';
 const top=h('div','cc-top',`<span>Opens Android controls</span><button title="Lock Vesper">⏻</button>`);top.lastChild.onclick=lock;
 const g=h('div','mini');
 const t=h('button','chip'+(torch?' on':''),'🔦 Flashlight');t.dataset.t='torch';t.onclick=()=>{const r=J(call('torch',!torch));r&&r.ok?V.onTorch(r.on):V.toast(r?r.error:'Failed')};
 const d=J(call('dnd'))||{},dn=h('button','chip'+(d.on?' on':''),'🌙 Do Not Disturb');
 dn.onclick=()=>{const r=J(call('setDnd',!d.on));if(!r||!r.granted){V.toast('Allow Do Not Disturb access first');call('openPanel','dndaccess')}else{d.on=r.on;dn.classList.toggle('on',r.on)}};
 const rg=J(call('ringer',null))||{},rb=h('button','chip','🔔 Sound: '+(rg.mode||'?'));
 rb.onclick=()=>{const o=['normal','vibrate','silent'],n=o[(o.indexOf(rg.mode)+1)%3],r=J(call('ringer',n));if(r&&r.ok){rg.mode=r.mode;rb.textContent='🔔 Sound: '+r.mode}else V.toast(r?r.error:'Failed');if(r&&!r.ok)call('openPanel','dndaccess')};
 const sn=h('button','chip','🔊 Sound settings');sn.onclick=()=>call('openPanel','sound');
 const rec=h('button','chip'+(recording?' on':''),recording?'⏹ Stop recording':'⏺ Screen recording');rec.dataset.t='record';rec.onclick=()=>{if(recording){call('stopScreenRecording')}else{V.closeCC();if(call('startScreenRecording')===false)V.toast('Screen recording is unavailable')}};
 g.append(t,dn,rb,sn,rec);
 const grid=h('div','mini');grid.style.marginTop='12px';panels.forEach(([i,l,p])=>{const b=h('button','chip',i+' '+l);b.onclick=()=>{V.closeCC();call('openPanel',p)};grid.append(b)});
 const sl=(lab,get,set)=>{const w=h('div','',`<b>${lab}</b>`),r=h('input');r.type='range';r.min=0;r.max=1;r.step=.01;r.value=get();r.oninput=()=>set(+r.value);w.append(r);return w};
 const med=h('div','media glass');med.style.marginTop='12px';drawMedia(med);
 cc.append(top,g,grid,med,sl('Brightness (this app\'s screen)',()=>V.get('bright',.85),v=>{V.set('bright',v);call('setBrightness',v)}),sl('Media volume',()=>call('getVolume'),v=>call('setVolume',v)),
  h('p','note','Wi-Fi, Bluetooth, mobile data, airplane mode, battery saver, location and hotspot open Android\'s own screens: Android does not let apps flip them silently.'))};
/* ---------- Media ---------- */
const lm=h('div','lmedia glass');lm.style.display='none';$('.lock').insertBefore(lm,$('.round'));
function mediaHtml(m){return m.ok?`${m.art?`<img src="data:image/png;base64,${m.art}">`:'🎵'}<div class="g"><b>${m.title||'Unknown'}</b><br><small>${m.artist||''}</small></div><button data-c="prev">⏮</button><button data-c="${m.playing?'pause':'play'}">${m.playing?'⏸':'▶'}</button><button data-c="next">⏭</button>`:null}
function bindMedia(el){el.querySelectorAll('button[data-c]').forEach(b=>b.onclick=e=>{e.stopPropagation();call('mediaCmd',b.dataset.c);setTimeout(refreshMedia,400)})}
function drawMedia(el){const m=J(call('media'))||{ok:false},hh=mediaHtml(m);
 if(hh){el.className='media glass lmedia';el.innerHTML=hh;bindMedia(el)}else{el.innerHTML='<small>No active media session.</small>'+(call('listenerEnabled')?'':'<br><button class="chip" style="height:44px;margin-top:8px">Allow notification access</button>');const b=el.querySelector('button');if(b)b.onclick=()=>call('openPanel','listener')}}
function refreshMedia(){const m=J(call('media'))||{ok:false},hh=mediaHtml(m);lm.style.display=hh?'flex':'none';if(hh){lm.innerHTML=hh;bindMedia(lm)}}
/* ---------- Notifications ---------- */
let seen=new Set(),first=true;
V.onNotifChange=()=>{const r=J(call('notifications'));refreshMedia();if(!r||!r.ok)return;const box=$('#lk-n');box.innerHTML='';
 const by={};r.list.forEach(n=>(by[n.pkg]=by[n.pkg]||[]).push(n));
 Object.values(by).forEach(l=>{const n=l[l.length-1],show=V.get('showlock',false),body=l.length>1?l.length+' notifications':(n.text||'Content hidden');
  const el=h('div','notif glass',`<div class="ni">${img(n.pkg)}</div><div style="flex:1"><b>${n.app}</b><span>${show||!V.locked?(n.title?n.title+': ':'')+body:'Notification'}</span></div><button class="chip" style="height:34px;padding:0 12px">✕</button>`);
  el.querySelector('button').onclick=e=>{e.stopPropagation();l.forEach(x=>call('dismiss',x.key))};el.onclick=()=>{V.unlock();call('launch',n.pkg)};box.append(el)});
 r.list.forEach(n=>{if(!seen.has(n.key)&&!first&&!V.locked&&!V.get('cc.focus',false)&&V.get('notif',true))V.alert(img(n.pkg),n.app,n.title?n.title+': '+(n.text||''):'New notification',()=>call('launch',n.pkg));seen.add(n.key)});first=false};
V.onResume=()=>{V.onNotifChange();call('getApps')};
/* ---------- Security & device pages ---------- */
const LV={low:'Low concern',review:'Worth reviewing',high:'High concern'};
V.showScan=r=>{if(!r||r.error)return V.toast('Could not read that app');const s=h('div','sheet'),c=h('div','');s.append(c);
 c.innerHTML=`<b>${r.label}</b><span class="lvl-${r.level}">${LV[r.level]}</span><small style="opacity:.6">${r.checks} checks run. ${r.findings.length} flagged.</small>`+r.findings.map(f=>`<div style="padding:8px 4px;border-top:1px solid #2a2f3c;background:none"><b>${f.t}</b><br><small style="opacity:.7">${f.d}</small></div>`).join('')+(r.findings.length?'':'<small>Nothing flagged. This does not prove an app is safe.</small>');
 const u=h('button','','Uninstall (Android asks to confirm)');u.onclick=()=>{s.remove();call('uninstall',r.pkg)};const x=h('button','','Close');x.onclick=()=>s.remove();c.append(u,x);s.onclick=e=>{if(e.target===s)s.remove()};$('#phone').append(s)};
V.onInstall=r=>{if(!r||r.error)return;const log=V.get('scanlog',[]);log.unshift({p:r.pkg,l:r.label,v:r.level,t:Date.now()});V.set('scanlog',log.slice(0,30));
 V.alert('🛡️','New app checked: '+r.label,`${LV[r.level]} (${r.findings.length} of ${r.checks} checks flagged)`,()=>V.showScan(r))};
let scanBox;V.onScan=l=>{if(!scanBox)return;scanBox.innerHTML='';l.forEach(r=>{const w=V.ui.row('🛡️',r.label,`<span class="lvl-${r.level}">${LV[r.level]}</span> · ${r.findings.length}/${r.checks} flagged`,null,()=>V.showScan(r));scanBox.append(w)});if(!l.length)scanBox.textContent='No apps found.'};
V.secPage=r=>{const {row}=V.ui;
 [['Only Android network-state access is requested; Vesper does not need internet access for its local interface',true],['Interface loads only packaged files; other addresses are blocked',true],['Settings stored with AES-256 in the Android Keystore',true],['Bridge accepts only allow-listed, validated calls',true],['New installs are checked automatically while Vesper runs',true],['Notification text hidden on lock screen',!V.get('showlock',false)]].forEach(([t,v])=>r.append(row(v?'✅':'⚠️',t)));
 r.append(row('🔔','Show notification text on lock screen','Off keeps previews private',V.ui.sw('showlock',false)));
 const b=row('🔍','Scan all installed apps',`${'15'} different checks per app`,null,()=>{scanBox.textContent='Scanning…';call('scanAll')});r.append(b);scanBox=h('div','');r.append(scanBox);
 r.append(row('🛡️','Notification access',call('listenerEnabled')?'Granted':'Not granted',null,()=>call('openPanel','listener')));
 const lg=V.get('scanlog',[]);if(lg.length){r.append(h('h3','','Recent installs'));lg.slice(0,8).forEach(x=>r.append(row('•',x.l,new Date(x.t).toLocaleString())))}
 r.append(h('p','note','Vesper cannot run a firewall: that needs a VPN service, which could interfere with banking apps, so Vesper does not install one. These checks review what an app is allowed to do. They are not an antivirus and cannot detect malware.'))};
V.devPage=r=>{const {row}=V.ui,b=J(call('battery'))||{},d=J(call('deviceInfo'))||{},gb=x=>(x/1073741824).toFixed(1)+' GB';
 [['🔋','Battery',b.ok?`${b.level}% · ${b.charging?'Charging':'Not charging'}`:'Unavailable'],['🌡️','Battery temperature',b.ok?b.temp+' °C':'Unavailable'],['❤️','Battery health',b.health||'Unavailable'],
  ['📱','Model',d.model],['🤖','Android',`${d.android} (API ${d.sdk})`],['💾','Storage free',d.storageFree?`${gb(d.storageFree)} of ${gb(d.storageTotal)}`:'Unavailable'],['🧠','RAM free',d.ramFree?`${gb(d.ramFree)} of ${gb(d.ramTotal)}`:'Unavailable']].forEach(([i,t,s])=>r.append(row(i,t,s)))};
V.appsPage=r=>{const {row}=V.ui;const hid=apps.filter(a=>a.hidden);r.append(h('h3','','Hidden apps'));
 if(!hid.length)r.append(h('p','note','No hidden apps. Long-press an app in the drawer to hide it.'));
 hid.forEach(a=>r.append(row('👁️',a.label,'Tap to unhide',null,()=>{call('setHidden',a.pkg,false);a.hidden=false;V.toast(a.label+' is visible again');r.querySelectorAll('.row').forEach(x=>x.textContent==='')})));
 r.append(row('🔔','Notification access',call('listenerEnabled')?'Granted':'Needed for lock-screen notifications and media',null,()=>call('openPanel','listener')));
 r.append(row('⚙️','Android app settings','',null,()=>call('openPanel','apps')))};
call('getApps');V.onNotifChange();
})();

V.onScreenshot=message=>V.toast(message);
