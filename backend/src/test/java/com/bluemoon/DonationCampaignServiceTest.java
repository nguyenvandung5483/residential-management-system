package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.donation.dto.DonationRequest;
import com.bluemoon.modules.donation.entity.DonationCampaign;
import com.bluemoon.modules.donation.entity.CampaignStatus;
import com.bluemoon.modules.donation.repository.DonationCampaignRepository;
import com.bluemoon.modules.donation.service.DonationCampaignService;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.receipt.repository.ReceiptRepository;
import com.bluemoon.modules.receipt.service.ReceiptService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class DonationCampaignServiceTest {
    private final DonationCampaignRepository campaigns = mock(DonationCampaignRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final ReceiptService receipts = mock(ReceiptService.class);
    private final ReceiptRepository receiptRows = mock(ReceiptRepository.class);
    private final org.springframework.context.ApplicationEventPublisher events = mock(org.springframework.context.ApplicationEventPublisher.class);
    private final DonationCampaignService service = new DonationCampaignService(campaigns, users, households, receipts, receiptRows, events);
    private final UserAccount staffAccount = new UserAccount("donation_staff", "hash", "Staff", Role.STAFF);
    private final SessionUser staff = new SessionUser(5L, "donation_staff", "Staff", Role.STAFF, 0);

    @BeforeEach void setup() { when(users.findById(5L)).thenReturn(Optional.of(staffAccount)); }

    @Test void queuesOneEmailPerAddressAndSkipsMissingEmails() {
        var campaign = new DonationCampaign("DGTEST", "Campaign", "Purpose", LocalDate.now(), LocalDate.now().plusDays(5), staffAccount);
        when(campaigns.findLockedById(11L)).thenReturn(Optional.of(campaign));
        var resident = new UserAccount("resident", "hash", "Resident", Role.RESIDENT);
        resident.updateContact("Resident", "resident@example.com", null);
        var duplicate = new UserAccount("duplicate", "hash", "Duplicate", Role.RESIDENT);
        duplicate.updateContact("Duplicate", "RESIDENT@example.com", null);
        var missing = new UserAccount("missing", "hash", "Missing", Role.RESIDENT);
        when(users.findByRoleAndActiveTrue(Role.RESIDENT)).thenReturn(java.util.List.of(resident, duplicate, missing));
        org.assertj.core.api.Assertions.assertThat(service.notifyResidents(staff, 11L)).isEqualTo(1);
        verify(events).publishEvent(new com.bluemoon.modules.donation.service.DonationCampaignEmail(
                "resident@example.com", "Resident", "DGTEST", "Campaign", "Purpose", campaign.getStartsOn(), campaign.getEndsOn()));
    }

    @Test void closedCampaignDoesNotQueueEmail() {
        var campaign = new DonationCampaign("DGTEST", "Campaign", "Purpose", LocalDate.now(), LocalDate.now().plusDays(5), staffAccount);
        campaign.close();
        when(campaigns.findLockedById(11L)).thenReturn(Optional.of(campaign));
        assertThatThrownBy(() -> service.notifyResidents(staff, 11L)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(events);
    }

    @Test void rejectsZeroAmountBeforeCampaignLookup() {
        assertThatThrownBy(() -> service.donate(staff, 11L, new DonationRequest(3L, 0L, null)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(campaigns, households, receipts);
    }

    @Test void rejectsClosedCampaignBeforeCreatingReceipt() {
        DonationCampaign campaign = new DonationCampaign("DG2026TEST0001", "Campaign", "Purpose",
                LocalDate.now().minusDays(3), LocalDate.now().plusDays(3), staffAccount);
        campaign.close();
        when(campaigns.findLockedById(11L)).thenReturn(Optional.of(campaign));
        assertThatThrownBy(() -> service.donate(staff, 11L, new DonationRequest(3L, 100L, null)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(households, receipts);
    }

    @Test void rejectsCampaignPastItsEndDate() {
        DonationCampaign campaign = new DonationCampaign("DG2026TEST0003", "Expired", "Purpose",
                LocalDate.now().minusDays(5), LocalDate.now().minusDays(1), staffAccount);
        when(campaigns.findLockedById(12L)).thenReturn(Optional.of(campaign));
        assertThatThrownBy(() -> service.donate(staff, 12L, new DonationRequest(3L, 100L, null)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(households, receipts);
    }

    @Test void openCampaignAcceptsRepeatedContributionsForSameHousehold() {
        DonationCampaign campaign = new DonationCampaign("DG2026TEST0002", "Campaign", "Purpose",
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(2), staffAccount);
        Household household = mock(Household.class);
        when(household.isResiding()).thenReturn(true);
        when(campaigns.findLockedById(11L)).thenReturn(Optional.of(campaign));
        when(households.findByIdForUpdate(3L)).thenReturn(Optional.of(household));
        service.donate(staff, 11L, new DonationRequest(3L, 100L, null));
        service.donate(staff, 11L, new DonationRequest(3L, 200L, "second time"));
        verify(receipts, times(2)).createDonationReceipt(any());
    }

    @Test void rejectsMovedOutHouseholdBeforeCreatingReceipt() {
        DonationCampaign campaign = new DonationCampaign("DG2026TEST0004", "Campaign", "Purpose",
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(2), staffAccount);
        Household movedOut = mock(Household.class);
        when(movedOut.isResiding()).thenReturn(false);
        when(campaigns.findLockedById(13L)).thenReturn(Optional.of(campaign));
        when(households.findByIdForUpdate(9L)).thenReturn(Optional.of(movedOut));
        assertThatThrownBy(() -> service.donate(staff, 13L, new DonationRequest(9L, 150_000L, null)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(receipts);
    }
}
