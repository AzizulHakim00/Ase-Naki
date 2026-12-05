(() => {
 const area=document.getElementById('local-area'),demo=document.getElementById('local-demo');
 const history=document.getElementById('local-history');
 const results=document.getElementById('local-results'),connection=document.getElementById('live-connection');
 let running=false,last=0,events,queued=false;
 const el=(tag,text,cls)=>{const node=document.createElement(tag);if(text!=null)node.textContent=text;if(cls)node.className=cls;return node;};
 const time=value=>value?new Date(value.endsWith('Z')?value:value+'+06:00').toLocaleString('en-GB',{timeZone:'Asia/Dhaka',day:'2-digit',month:'short',year:'numeric',hour:'2-digit',minute:'2-digit',second:'2-digit',hour12:true})+' (Dhaka)':'No fresh observation';
 async function refresh(force=false) {
  if(document.hidden)return;
  if(running){if(force)queued=true;return;}
  if(!force && Date.now()-last<5000)return;
  running=true; const selection=area.value+':'+demo.value;
  try {
   const response=await fetch('/api/local/status?demo='+demo.value+(area.value?'&area='+encodeURIComponent(area.value):''),{cache:'no-store',signal:AbortSignal.timeout(20000)});
   if(!response.ok)throw Error('Unavailable');const data=await response.json();
   if(selection!==area.value+':'+demo.value)return;
   const content=document.createDocumentFragment();
   if(data.demonstration)content.append(el('p','Demonstration evidence — excluded from real service conditions.','alert alert-info'));
   const visible=data.incidents.filter(i=>history.checked||i.accounts>0);
   if(!visible.length) {const empty=el('section',null,'panel');empty.append(el('h2','Unknown — no fresh observations for this selection'),el('p','No evidence is not proof of normal service. Share a first-hand observation to get started.'));content.append(empty);}
   for(const incident of visible) {
    const card=el('article',null,'panel');card.append(el('h2',incident.name),el('span',incident.state,'status-pill status-warning'),el('p',`${incident.accounts} distinct accounts · ${incident.working} working · ${incident.affected} affected`),el('small','Newest: '+time(incident.newest)),el('small','Last fresh evidence expires: '+time(incident.expiresAt)));
    const links=el('div',null,'action-row');for(const id of incident.reportIds){const a=el('a','Report #'+id,'btn btn-soft');a.href='/reports/'+id;links.append(a);}card.append(links);content.append(card);
   }
   const probes=el('section',null,'panel');probes.append(el('h2','Opt-in connectivity probes'));
   if(!data.probes.length)probes.append(el('p','No enrolled probe is reporting for this selection. Local network conditions are unknown.'));
   for(const probe of data.probes){const item=el('article',null,'probe-reading');item.append(el('strong',probe.name+' · '+probe.areaName),el('p',probe.state),el('small','Observed: '+time(probe.observedAt)));probes.append(item);}content.append(probes);
   results.replaceChildren(content);last=Date.now();connection.textContent='Updated '+time(data.checkedAt)+' · waiting for new evidence';
  }catch(_){connection.textContent='Connection interrupted. Displayed evidence may be older; reconnecting…';}
  finally{running=false;if(queued){queued=false;refresh(true);}}
 }
 function connect(){if(events)events.close();if(document.hidden)return;events=new EventSource('/api/local/events');events.addEventListener('update',()=>refresh());events.onerror=()=>{connection.textContent='Live connection reconnecting; periodic checks remain active.';};refresh(true);}
 history.addEventListener('change',()=>refresh(true));
 area.addEventListener('change',()=>refresh(true));demo.addEventListener('change',()=>refresh(true));
 document.addEventListener('visibilitychange',connect);window.setInterval(()=>refresh(),20000);connect();
})();
