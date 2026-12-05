package com.azizul.asenaki.local;
import com.azizul.asenaki.location.AreaRepository;
import com.azizul.asenaki.report.UtilityStatus;
import java.util.*;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Controller @RequiredArgsConstructor
public class LocalController {
 private final LocalStatusService local;
 private final ProbeService probes;
 private final LiveUpdates live;
 private final AreaRepository areas;
 @GetMapping("/local-status") public String page(Model model){model.addAttribute("areas",areas.findAllByOrderByNameAsc());return "local-status";}
 @GetMapping("/api/local/status") @ResponseBody
 public Map<String,Object> status(@RequestParam(required=false) Long area,@RequestParam(defaultValue="false") boolean demo) {
  return Map.of("checkedAt",java.time.Instant.now(),"freshnessMinutes",15,"demonstration",demo,"incidents",local.incidents(area,demo),"probes",probes.publicViews(area,demo));
 }
 @GetMapping(value="/api/local/events",produces="text/event-stream") @ResponseBody
 public SseEmitter events(){return live.connect();}
 @PostMapping("/reports/{id}/confirm") public String confirm(@PathVariable Long id,@RequestParam UtilityStatus status,Authentication auth,RedirectAttributes flash){
  boolean recorded=local.confirm(id,status,auth.getName());flash.addFlashAttribute("success",recorded?"Your current observation was recorded. Each account counts once per incident.":"Please wait one minute between observations on the same report. Your earlier observation remains recorded.");return "redirect:/reports/"+id;
 }
 @GetMapping("/monitoring-devices") public String devices(Authentication auth,Model model){
  model.addAttribute("devices",probes.mine(auth.getName()));model.addAttribute("areas",areas.findAllByOrderByNameAsc());return "devices";
 }
 @PostMapping("/monitoring-devices") public String enroll(Authentication auth,@RequestParam(required=false) Long areaId,@RequestParam(defaultValue="") String name,RedirectAttributes flash,Model model){
  try { flash.addFlashAttribute("probeToken",probes.enroll(auth.getName(),areaId,name));return "redirect:/monitoring-devices"; }
  catch(IllegalArgumentException e) {
   model.addAttribute("enrollmentError",e.getMessage());model.addAttribute("deviceName",name);model.addAttribute("selectedArea",areaId);
   return devices(auth,model);
  }
 }
 @PostMapping("/monitoring-devices/{id}/revoke") public String revoke(Authentication auth,@PathVariable Long id){probes.revoke(auth.getName(),id);return "redirect:/monitoring-devices";}
 @GetMapping("/monitoring-devices/{id}/history") @ResponseBody public Object history(Authentication auth,@PathVariable Long id){return probes.history(auth.getName(),id);}
 @PostMapping("/api/probes/heartbeat") @ResponseBody @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
 public void heartbeat(@RequestHeader(value="Authorization",required=false) String authorization,@Valid @RequestBody ProbeService.Batch body){probes.ingest(authorization,body);}
}
