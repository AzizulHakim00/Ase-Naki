package com.azizul.asenaki.local;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.azizul.asenaki.config.DemoAccountsSeeder;
import com.azizul.asenaki.user.*;
import com.azizul.asenaki.location.AreaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service @RequiredArgsConstructor
public class ProbeService {
 private final ProbeDeviceRepository devices;
 private final ProbeSampleRepository samples;
 private final UserService users;
 private final UserRepository accounts;
 private final AreaRepository areas;
 public record Sample(@NotBlank @Pattern(regexp="[a-zA-Z0-9-]{1,64}") String eventId,
    @NotNull Instant observedAt,@Min(0) @Max(3) int successfulChecks,@Min(1) @Max(3) int totalChecks) {}
 public record Batch(@NotEmpty @Size(max=30) List<@Valid Sample> samples) {}
 public record DeviceView(Long id,String name,Long areaId,String areaName,String state,Instant observedAt,Instant lastContact,boolean demonstration) {}
 public static String hash(String token) {
  try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
  catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
 }
 @Transactional public String enroll(String email,Long area,String name) {
  var u=users.findByEmail(email);
  if(area==null || !areas.existsById(area)) throw new IllegalArgumentException("Choose an available area for this device.");
  if(name==null || name.strip().isEmpty() || name.length()>60) throw new IllegalArgumentException("Choose a device name of 1–60 characters.");
  if(devices.findByOwnerIdOrderByIdDesc(u.getId()).stream().filter(d->d.isActiveAt(Instant.now())).count()>=3) throw new IllegalArgumentException("Revoke an existing device before adding another (maximum 3).");
  byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
  String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  var d=new ProbeDevice();d.setOwnerId(u.getId());d.setAreaId(area);d.setName(name.strip());d.setTokenHash(hash(token));d.setCreatedAt(Instant.now());d.setDemonstration(DemoAccountsSeeder.isDemo(email));devices.save(d);return token;
 }
 @Transactional public void revoke(String email,Long id) {
  var d=devices.findById(id).orElseThrow();
  if(!d.getOwnerId().equals(users.findByEmail(email).getId())) throw new org.springframework.security.access.AccessDeniedException("Device ownership required");
  d.setRevoked(true);devices.save(d);
 }
 @Transactional public void ingest(String authorization,Batch batch) {
  if(authorization==null || !authorization.startsWith("Bearer ") || authorization.length()>150) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  var d=devices.findByTokenHash(hash(authorization.substring(7))).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  var now=Instant.now();
  if(!d.isActiveAt(now) || !accounts.findById(d.getOwnerId()).map(UserAccount::isEnabled).orElse(false)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  if(d.getLastContact()!=null && d.getLastContact().plusSeconds(25).isAfter(now)) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
  for(var s:batch.samples()) {
   if(s.observedAt().isAfter(now.plusSeconds(30)) || s.observedAt().isBefore(now.minus(Duration.ofDays(1))) || s.successfulChecks()>s.totalChecks()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid observation time or check counts");
   if(samples.existsByDeviceIdAndEventId(d.getId(),s.eventId())) continue;
   var item=new ProbeSample();item.setDeviceId(d.getId());item.setEventId(s.eventId());item.setObservedAt(s.observedAt());item.setSuccessfulChecks(s.successfulChecks());item.setTotalChecks(s.totalChecks());samples.save(item);
   if(d.getLatestObservedAt()==null || s.observedAt().isAfter(d.getLatestObservedAt())) {
    d.setLatestObservedAt(s.observedAt());d.setSuccessfulChecks(s.successfulChecks());d.setTotalChecks(s.totalChecks());
   }
  }
  d.setLastContact(now);devices.save(d);
 }
 public static String state(ProbeDevice d,Instant now) {
  if(!d.isActiveAt(now)) return d.isRevoked()?"Monitoring stopped — access revoked":"Monitoring stopped — token expired";
  if(d.getLatestObservedAt()==null) return "Unknown — waiting for first sample";
  if(d.getLatestObservedAt().plusSeconds(150).isBefore(now)) return "Device unreachable — power and internet undetermined";
  return d.getSuccessfulChecks()==0?"Connectivity checks failed — cause unverified":d.getSuccessfulChecks().equals(d.getTotalChecks())?"Connectivity checks passing":"Partial connectivity — some targets unreachable";
 }
 @Transactional(readOnly=true) public List<ProbeDevice> mine(String email) { return devices.findByOwnerIdOrderByIdDesc(users.findByEmail(email).getId()); }
 @Transactional(readOnly=true) public List<ProbeSample> history(String email,Long id) {
  var d=devices.findById(id).orElseThrow();if(!d.getOwnerId().equals(users.findByEmail(email).getId())) throw new org.springframework.security.access.AccessDeniedException("Device ownership required");return samples.findTop30ByDeviceIdOrderByObservedAtDesc(id);
 }
 @Transactional(readOnly=true) public List<DeviceView> publicViews(Long area,boolean demo) {
  return devices.findTop200ByRevokedFalseAndDemonstrationOrderByIdDesc(demo).stream().filter(d->d.isActiveAt(Instant.now())).filter(d->area==null||area.equals(d.getAreaId()))
    .filter(d->accounts.findById(d.getOwnerId()).map(UserAccount::isEnabled).orElse(false))
    .map(d->new DeviceView(d.getId(),"Community probe",d.getAreaId(),areas.findById(d.getAreaId()).map(a->a.getDisplayName()).orElse("Unknown area"),state(d,Instant.now()),d.getLatestObservedAt(),d.getLastContact(),demo)).toList();
 }
 @org.springframework.scheduling.annotation.Scheduled(fixedDelay=86400000,initialDelay=600000)
 @Transactional public void retainRecentHistory() { samples.deleteByObservedAtBefore(Instant.now().minus(Duration.ofDays(7))); }
}
