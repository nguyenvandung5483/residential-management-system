package com.bluemoon.modules.household;

import com.bluemoon.security.SessionUser;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.user.entity.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/api")
public class HouseholdController {
 private final JdbcTemplate jdbc;
 private final UserRepository users;
 public HouseholdController(JdbcTemplate jdbc,UserRepository users) { this.jdbc=jdbc;this.users=users; }
 public record CreateRequest(@NotNull @Positive Long apartmentId,@NotBlank @Size(max=120) String name, @NotNull @Positive Long ownerUserId) {}
 public record RepresentativeRequest(@NotNull @Positive Long residentId) {}
 private Role authorizeManager(SessionUser actor) {
  var current=users.findLockedById(actor.id()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  if (!current.isActive()||current.getAuthVersion()!=actor.authVersion()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  if(current.getRole()!=Role.ADMIN && current.getRole()!=Role.OWNER) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  return current.getRole();
 }
 private void requireOwnedHousehold(SessionUser actor, Role role, long householdId) {
  if(role==Role.OWNER && jdbc.queryForObject("select count(*) from households where id=? and owner_user_id=? and active",Long.class,householdId,actor.id())==0)
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
 }
 private Map<String,Object> household(long id, Long ownerId) {
  var rows=jdbc.queryForList("select cast(h.id as char) id,concat('HG-',lpad(h.id,6,'0')) code,cast(h.apartment_id as char) apartmentId,a.code apartmentCode,h.active,h.name,cast(h.owner_user_id as char) ownerUserId,u.full_name ownerName,u.username ownerUsername,cast(h.representative_id as char) representativeId,r.full_name representativeName,r.phone,(select count(*) from residents m where m.household_id=h.id and m.active) memberCount from households h join apartments a on a.id=h.apartment_id left join residents r on r.id=h.representative_id left join users u on u.id=h.owner_user_id where h.id=?",id);
  if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  if(ownerId!=null && !ownerId.toString().equals(String.valueOf(rows.get(0).get("ownerUserId")))) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  return rows.get(0);
 }
 private Map<String,Object> page(List<Map<String,Object>> items,long count,int page,int size) {
  return Map.of("items",items,"totalElements",count,"page",page,"size",size,"totalPages",(count+size-1)/size);
 }
 private void validatePage(String q,int page,int size) {
  if(q.length()>120||page<0||size<1||size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
 }
 @GetMapping("/households")
 public Map<String,Object> list(@AuthenticationPrincipal SessionUser actor,@RequestParam(defaultValue="") String q,@RequestParam(required=false) Long apartmentId,
   @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
  validatePage(q,page,size);
  Long ownerId=actor.role()==Role.OWNER?actor.id():null;
  String where=" from households h join apartments a on a.id=h.apartment_id left join residents r on r.id=h.representative_id left join users u on u.id=h.owner_user_id where (? is null or h.apartment_id=?) and (? is null or h.owner_user_id=?) and (locate(lower(?),lower(concat('HG-',lpad(h.id,6,'0'),' ',a.code,' ',h.name,' ',coalesce(u.full_name,''),' ',coalesce(r.full_name,''))))>0)";
  var ids=jdbc.queryForList("select h.id"+where+" order by h.id desc limit ? offset ?",Long.class,apartmentId,apartmentId,ownerId,ownerId,q.strip(),size,(long)page*size);
  return page(ids.stream().map(value->household(value,ownerId)).toList(),jdbc.queryForObject("select count(*)"+where,Long.class,apartmentId,apartmentId,ownerId,ownerId,q.strip()),page,size);
 }
 @GetMapping("/households/{id}")
 public Map<String,Object> detail(@AuthenticationPrincipal SessionUser actor,@PathVariable long id) {
  var result=new LinkedHashMap<>(household(id,actor.role()==Role.OWNER?actor.id():null));
  result.put("members",members(id)); return result;
 }
 private List<Map<String,Object>> members(long id) {
  return jdbc.queryForList("select cast(id as char) id,cast(household_id as char) householdId,full_name fullName,birth_date birthDate,gender,relationship,phone,identity_number identityNumber,active from residents where household_id=? order by id",id);
 }
 private long insertMember(long householdId,ResidentRequest r) {
  jdbc.update("insert into residents(household_id,full_name,birth_date,gender,relationship,phone,identity_number) values(?,?,?,?,?,?,?)",
   householdId,r.fullName(),r.birthDate(),r.gender(),r.relationship(),r.phone(),r.identityNumber());
  return jdbc.queryForObject("select last_insert_id()",Long.class);
 }
 @PostMapping("/households") @ResponseStatus(HttpStatus.CREATED) @Transactional
 public Map<String,Object> create(@AuthenticationPrincipal SessionUser actor,@Valid @RequestBody CreateRequest request) {
  users.lockAccountManagement();
  Role role=authorizeManager(actor);
  Long requestedOwnerId=role==Role.OWNER?actor.id():request.ownerUserId();
  var owner=users.findLockedById(requestedOwnerId).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Không tìm thấy tài khoản chủ hộ"));
  if(owner.getRole()!=Role.OWNER || !owner.isActive()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Chọn tài khoản Chủ hộ đang hoạt động");
  var apartment=jdbc.queryForList("select id,owner_user_id from apartments where id=? and status='ACTIVE' for update",request.apartmentId());
  if(apartment.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Căn hộ không hoạt động");
  if(jdbc.queryForObject("select count(*) from households where apartment_id=? and active",Long.class,request.apartmentId())>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"Căn hộ đã có hộ đang hoạt động");
  Object apartmentOwner=apartment.get(0).get("owner_user_id");
  if(apartmentOwner!=null && ((Number)apartmentOwner).longValue()!=requestedOwnerId) throw new ResponseStatusException(HttpStatus.CONFLICT,"Chọn đúng chủ hộ đã gắn với căn hộ");
  if(role==Role.OWNER && apartmentOwner==null) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Chủ hộ chỉ tạo hộ cho căn hộ đã được quản trị viên gắn tài khoản");
  jdbc.update("update apartments set owner_user_id=? where id=?",requestedOwnerId,request.apartmentId());
  jdbc.update("insert into households(apartment_id,name,owner_user_id) values(?,?,?)",request.apartmentId(),request.name().strip(),requestedOwnerId);
  long id=jdbc.queryForObject("select last_insert_id()",Long.class);

  return detail(actor,id);
 }
 private void lockHousehold(long id) {
  if(jdbc.queryForList("select id from households where id=? and active for update",id).isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
 }
 @PostMapping("/households/{id}/members") @ResponseStatus(HttpStatus.CREATED) @Transactional
 public Map<String,Object> add(@AuthenticationPrincipal SessionUser actor,@PathVariable long id,@Valid @RequestBody ResidentRequest r) {
  Role role=authorizeManager(actor);requireOwnedHousehold(actor,role,id);lockHousehold(id);insertMember(id,r);return detail(actor,id);
 }
 @PutMapping("/households/{id}/members/{residentId}") @Transactional
 public Map<String,Object> edit(@AuthenticationPrincipal SessionUser actor,@PathVariable long id,@PathVariable long residentId,@Valid @RequestBody ResidentRequest r) {
  Role role=authorizeManager(actor);requireOwnedHousehold(actor,role,id);lockHousehold(id);
  int changed=jdbc.update("update residents set full_name=?,birth_date=?,gender=?,relationship=?,phone=?,identity_number=? where id=? and household_id=? and active",
   r.fullName(),r.birthDate(),r.gender(),r.relationship(),r.phone(),r.identityNumber(),residentId,id);
  if(changed==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  return detail(actor,id);
 }
 @PutMapping("/households/{id}/representative") @Transactional
 public Map<String,Object> representative(@AuthenticationPrincipal SessionUser actor,@PathVariable long id,@Valid @RequestBody RepresentativeRequest r) {
  Role role=authorizeManager(actor);requireOwnedHousehold(actor,role,id);lockHousehold(id);
  if(jdbc.queryForObject("select count(*) from residents where id=? and household_id=? and active",Long.class,r.residentId(),id)==0)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Người đại diện phải là thành viên hiện tại");
  jdbc.update("update households set representative_id=? where id=?",r.residentId(),id);return detail(actor,id);
 }
 @GetMapping("/residents")
 public Map<String,Object> residents(@RequestParam(defaultValue="") String q,@RequestParam(required=false) Long householdId,
  @RequestParam(required=false) Long apartmentId,@RequestParam(required=false) Boolean active,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
  validatePage(q,page,size);
  String where=" from residents r join households h on h.id=r.household_id join apartments a on a.id=h.apartment_id where locate(lower(?),lower(r.full_name))>0 and (? is null or r.household_id=?) and (? is null or h.apartment_id=?) and (? is null or r.active=?)";
  Object[] args={q.strip(),householdId,householdId,apartmentId,apartmentId,active,active};
  var parameters=new ArrayList<Object>(Arrays.asList(args));parameters.add(size);parameters.add((long)page*size);
  return page(jdbc.queryForList("select cast(r.id as char) id,r.full_name fullName,r.birth_date birthDate,r.gender,r.relationship,r.phone,r.active,cast(h.id as char) householdId,concat('HG-',lpad(h.id,6,'0')) householdCode,a.code apartmentCode"+where+" order by r.id desc limit ? offset ?",parameters.toArray()),
   jdbc.queryForObject("select count(*)"+where,Long.class,args),page,size);
 }
}
