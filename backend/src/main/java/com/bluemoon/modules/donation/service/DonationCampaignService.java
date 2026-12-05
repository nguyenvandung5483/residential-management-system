package com.bluemoon.modules.donation.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.donation.dto.*;
import com.bluemoon.modules.donation.entity.*;
import com.bluemoon.modules.donation.repository.DonationCampaignRepository;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.receipt.dto.*;
import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.service.ReceiptService;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.modules.user.entity.*;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class DonationCampaignService {
 private final DonationCampaignRepository campaigns; private final UserRepository users; private final HouseholdRepository households; private final ReceiptService receipts; private final ReceiptRepository receiptRows;
 public DonationCampaignService(DonationCampaignRepository c,UserRepository u,HouseholdRepository h,ReceiptService r,ReceiptRepository rr){campaigns=c;users=u;households=h;receipts=r;receiptRows=rr;}
 @Transactional(readOnly=true) public DonationStatistics statistics(SessionUser actor,long campaignId){management(actor);if(!campaigns.existsById(campaignId))throw missing();Object[] row=receiptRows.donationStatistics(campaignId);return new DonationStatistics(((Number)row[0]).longValue(),((Number)row[1]).longValue(),((Number)row[2]).longValue());}
 @Transactional(readOnly=true) public PageResponse<CampaignResponse> list(SessionUser actor,String status,String q,int page,int size){requireActor(actor); CampaignStatus s=QueryUtils.parseEnum(status==null||status.isBlank()?null:status.strip().toUpperCase(Locale.ROOT),CampaignStatus.class,"status","Trạng thái đợt phải là OPEN hoặc CLOSED"); String pattern=QueryUtils.toLikePattern(q,120,"q","Từ khóa tối đa 120 ký tự",false);var result=campaigns.search(s,pattern,QueryUtils.pageRequest(page,size,"startsOn,desc",Set.of("startsOn","endsOn","name","createdAt")));return PageResponse.from(result.map(CampaignResponse::from));}
 @Transactional public CampaignResponse create(SessionUser actor,CampaignRequest req){UserAccount user=management(actor);validate(req);String code=generateCode();return CampaignResponse.from(campaigns.saveAndFlush(new DonationCampaign(code,req.name().strip(),req.purpose().strip(),req.startsOn(),req.endsOn(),user)));}
 @Transactional public CampaignResponse update(SessionUser actor,long id,CampaignRequest req){management(actor);validate(req);DonationCampaign c=campaigns.findLockedById(id).orElseThrow(DonationCampaignService::missing);LocalDate today=today();if(c.getStatus()!=CampaignStatus.OPEN||!today.isBefore(c.getStartsOn())) throw conflict("Chỉ được sửa đợt OPEN trước ngày bắt đầu");if(req.startsOn().isBefore(today))throw QueryUtils.invalid("startsOn","Ngày bắt đầu không được ở quá khứ");c.edit(req.name().strip(),req.purpose().strip(),req.startsOn(),req.endsOn());return CampaignResponse.from(c);}
 @Transactional public CampaignResponse close(SessionUser actor,long id){management(actor);DonationCampaign c=campaigns.findLockedById(id).orElseThrow(DonationCampaignService::missing);c.close();return CampaignResponse.from(c);}
 @Transactional public ReceiptResponse donate(SessionUser actor,long campaignId,DonationRequest req){UserAccount staff=management(actor);if(req.amount()==null||req.amount()<=0)throw QueryUtils.invalid("amount","Số tiền phải lớn hơn 0");if(req.note()!=null&&req.note().length()>500)throw QueryUtils.invalid("note","Ghi chú tối đa 500 ký tự");DonationCampaign c=campaigns.findLockedById(campaignId).orElseThrow(DonationCampaignService::missing);LocalDate today=today();if(c.getStatus()!=CampaignStatus.OPEN||today.isBefore(c.getStartsOn())||today.isAfter(c.getEndsOn()))throw conflict("Đợt đóng góp chưa mở, đã hết hạn hoặc đã đóng");Household h=households.findByIdForUpdate(req.householdId()).orElseThrow(()->new BusinessException(HttpStatus.NOT_FOUND,"HOUSEHOLD_NOT_FOUND","Không tìm thấy hộ gia đình",Map.of()));String title=c.getName();return receipts.createDonationReceipt(new CreateDonationReceiptCommand(c.getId(),h.getId(),title,List.of(new ReceiptItemSnapshot(title,"VND","1 lần",null,req.amount())),req.amount(),PaymentMethod.CASH,staff.getId(),"CASH_COUNTER",null,req.note()));}
 private static void validate(CampaignRequest r){if(r==null)throw QueryUtils.invalid("campaign","Thiếu thông tin đợt đóng góp");if(r.name()==null||r.name().isBlank()||r.name().length()>150)throw QueryUtils.invalid("name","Tên đợt bắt buộc, tối đa 150 ký tự");if(r.purpose()==null||r.purpose().isBlank()||r.purpose().length()>500)throw QueryUtils.invalid("purpose","Mục đích bắt buộc, tối đa 500 ký tự");if(r.startsOn()==null||r.endsOn()==null||r.endsOn().isBefore(r.startsOn()))throw QueryUtils.invalid("endsOn","Ngày kết thúc không được trước ngày bắt đầu");}
 private UserAccount management(SessionUser a){UserAccount u=requireActor(a);if(u.getRole()!=Role.ADMIN&&u.getRole()!=Role.STAFF)throw new BusinessException(HttpStatus.FORBIDDEN,"FORBIDDEN","Không có quyền quản lý đợt đóng góp",Map.of());return u;}
 private UserAccount requireActor(SessionUser a){return users.findById(a.id()).filter(UserAccount::isActive).orElseThrow(()->new BusinessException(HttpStatus.UNAUTHORIZED,"UNAUTHENTICATED","Vui lòng đăng nhập lại",Map.of()));}
 private static LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));}
 private static String generateCode(){return "DG"+today().getYear()+UUID.randomUUID().toString().replace("-","").substring(0,12).toUpperCase(Locale.ROOT);}
 private static BusinessException missing(){return new BusinessException(HttpStatus.NOT_FOUND,"CAMPAIGN_NOT_FOUND","Không tìm thấy đợt đóng góp",Map.of());}
 private static BusinessException conflict(String message){return new BusinessException(HttpStatus.CONFLICT,"CAMPAIGN_NOT_OPEN",message,Map.of());}
}
