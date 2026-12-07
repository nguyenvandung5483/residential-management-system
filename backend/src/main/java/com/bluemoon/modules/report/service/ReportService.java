package com.bluemoon.modules.report.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.report.dto.DashboardResponse;
import com.bluemoon.modules.report.dto.DonationReportResponse;
import com.bluemoon.modules.report.dto.ResidencyReportResponse;
import com.bluemoon.modules.report.repository.ReportRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private static final Set<String> CAMPAIGN_STATUSES = Set.of("OPEN", "CLOSED");

    private final ReportRepository repository;
    private final AdminWriteGuard guard;
    private final UserRepository users;

    public ReportService(ReportRepository repository, AdminWriteGuard guard, UserRepository users) {
        this.repository = repository;
        this.guard = guard;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public DonationReportResponse donations(SessionUser actor, LocalDate fromDate, LocalDate toDate, String status) {
        guard.authorizeManagementRead(actor, "Không có quyền xem thống kê đóng góp toàn chung cư");
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw QueryUtils.invalid("toDate", "Đến ngày phải lớn hơn hoặc bằng từ ngày");
        }
        String normalizedStatus = QueryUtils.optional(status);
        if (normalizedStatus != null && !CAMPAIGN_STATUSES.contains(normalizedStatus)) {
            throw QueryUtils.invalid("status", "Trạng thái đợt đóng góp phải là OPEN hoặc CLOSED");
        }
        Instant paidFrom = fromDate != null
                ? fromDate.atStartOfDay(ReportRepository.VIETNAM_ZONE).toInstant()
                : null;
        Instant paidToExclusive = toDate != null
                ? toDate.plusDays(1).atStartOfDay(ReportRepository.VIETNAM_ZONE).toInstant()
                : null;
        return repository.donationReport(fromDate, toDate, paidFrom, paidToExclusive, normalizedStatus);
    }

    @Transactional(readOnly = true)
    public ResidencyReportResponse residency(
            SessionUser actor,
            LocalDate asOfDate,
            LocalDate fromDate,
            LocalDate toDate) {
        guard.authorizeManagementRead(actor, "Không có quyền xem thống kê cư trú toàn chung cư");
        LocalDate resolvedAsOf = asOfDate != null ? asOfDate : LocalDate.now(ReportRepository.VIETNAM_ZONE);
        LocalDate resolvedTo = toDate != null
                ? toDate
                : (fromDate != null && fromDate.isAfter(resolvedAsOf) ? fromDate : resolvedAsOf);
        LocalDate resolvedFrom = fromDate != null ? fromDate : resolvedTo.withDayOfMonth(1);
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw QueryUtils.invalid("toDate", "Đến ngày phải lớn hơn hoặc bằng từ ngày");
        }
        return repository.residencyReport(resolvedAsOf, resolvedFrom, resolvedTo);
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard(SessionUser actor) {
        if (actor == null) {
            throw expired();
        }
        var current = users.findById(actor.id()).orElseThrow(ReportService::expired);
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()) {
            throw expired();
        }
        LocalDate today = LocalDate.now(ReportRepository.VIETNAM_ZONE);
        if (current.getRole() == Role.ADMIN || current.getRole() == Role.STAFF) {
            return new DashboardResponse(
                    current.getRole().name(),
                    "MANAGEMENT",
                    today,
                    repository.managementOverview(today),
                    null);
        }
        return new DashboardResponse(
                current.getRole().name(),
                "RESIDENT",
                today,
                null,
                repository.residentOverview(current.getId(), today));
    }

    private static BusinessException expired() {
        return new BusinessException(
                HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED",
                "Thông tin đăng nhập đã thay đổi. Vui lòng đăng nhập lại",
                Map.of());
    }
}
