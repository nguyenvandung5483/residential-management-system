package com.bluemoon.modules.donation.repository;
import com.bluemoon.modules.donation.entity.DonationCampaign;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface DonationCampaignRepository extends JpaRepository<DonationCampaign,Long> {
 boolean existsByCodeIgnoreCase(String code);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select c from DonationCampaign c where c.id=:id") Optional<DonationCampaign> findLockedById(@Param("id") Long id);
 @Query("select c from DonationCampaign c where (:status is null or c.status=:status) and (:pattern is null or lower(c.code) like :pattern escape '!' or lower(c.name) like :pattern escape '!' or lower(c.purpose) like :pattern escape '!')")
 Page<DonationCampaign> search(@Param("status") com.bluemoon.modules.donation.entity.CampaignStatus status,@Param("pattern") String pattern,Pageable pageable);
}
