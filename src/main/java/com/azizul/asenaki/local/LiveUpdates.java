package com.azizul.asenaki.local;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
@Component
public class LiveUpdates {
 private final CopyOnWriteArrayList<SseEmitter> clients=new CopyOnWriteArrayList<>();
 public synchronized SseEmitter connect() {
  if(clients.size()>=100) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS);
  var emitter=new SseEmitter(30000L);clients.add(emitter);
  emitter.onCompletion(()->clients.remove(emitter));emitter.onTimeout(()->{clients.remove(emitter);emitter.complete();});emitter.onError(e->clients.remove(emitter));
  try { emitter.send(SseEmitter.event().name("update").data("connected")); }catch(Exception e){clients.remove(emitter);emitter.complete();}
  return emitter;
 }
 @org.springframework.context.event.EventListener(org.springframework.context.event.ContextClosedEvent.class)
 public void closeConnections() { for(var client:clients) client.complete(); clients.clear(); }
 @org.springframework.scheduling.annotation.Scheduled(fixedDelay=10000)
 public void tick() {
  for(var client:clients) try{client.send(SseEmitter.event().name("update").data("refresh"));}
  catch(Exception failure){clients.remove(client);client.complete();}
 }
}
