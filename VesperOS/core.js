/* Vesper core: state store, DOM helpers, native bridge (swap for Android-native later) */
(function(){
const V=window.V={};let st={};
const nat=!!window.VesperNative;
if(nat){try{const raw=JSON.parse(window.VesperNative.getPrefs()||'{}');for(const k in raw){try{st[k]=JSON.parse(raw[k])}catch(e){}}}catch(e){}}
else try{st=JSON.parse(localStorage.getItem('vesper')||'{}')}catch(e){}
V.get=(k,d)=>k in st?st[k]:d;
V.set=(k,v)=>{st[k]=v;if(nat){try{window.VesperNative.putPref(k,JSON.stringify(v))}catch(e){}}else try{localStorage.setItem('vesper',JSON.stringify(st))}catch(e){}document.dispatchEvent(new CustomEvent('v:'+k,{detail:v}))};
V.$=(s,r=document)=>r.querySelector(s);
V.h=(t,c,html)=>{const e=document.createElement(t);if(c)e.className=c;if(html!=null)e.innerHTML=html;return e};
V.haptic=(ms=10)=>{try{navigator.vibrate&&navigator.vibrate(ms)}catch(e){}};
/* Real Android actions exist only when running inside the launcher APK (VesperNative). */
V.native={available:!!window.VesperNative,call(m,...a){try{return window.VesperNative&&window.VesperNative[m]&&window.VesperNative[m](...a)}catch(e){}}};
V.accent=c=>document.documentElement.style.setProperty('--accent',c);
V.blur=n=>document.documentElement.style.setProperty('--blur',n+'px');
V.bright=v=>{V.$('#dimmer').style.opacity=(0.65*(1-v)).toFixed(2)};
document.addEventListener('v:bright',e=>V.bright(e.detail));
V.accent(V.get('accent','#5b9bff'));V.blur(V.get('blurpx',26));V.bright(V.get('bright',.85));
})();
