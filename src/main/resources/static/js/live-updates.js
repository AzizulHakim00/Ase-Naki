(() => {
 const selector=location.pathname==='/dashboard'?'#area-updates':location.pathname==='/'?'#reports':null;
 if(!selector)return;
 let events,running=false,last=0;
 async function refresh(){
  if(document.hidden||running||Date.now()-last<10000)return;
  running=true;
  try{const response=await fetch(location.pathname,{cache:'no-store',signal:AbortSignal.timeout(20000)});if(!response.ok)return;
   const html=new DOMParser().parseFromString(await response.text(),'text/html');const next=html.querySelector(selector),current=document.querySelector(selector);
   if(next&&current&&!current.contains(document.activeElement))current.replaceWith(next);last=Date.now();
  }catch(_){}finally{running=false;}
 }
 function connect(){events?.close();if(document.hidden)return;events=new EventSource('/api/local/events');events.addEventListener('update',refresh);}
 document.addEventListener('visibilitychange',connect);setInterval(refresh,30000);connect();
})();
