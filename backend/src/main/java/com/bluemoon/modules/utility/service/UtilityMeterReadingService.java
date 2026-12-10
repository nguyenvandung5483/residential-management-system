package com.bluemoon.modules.utility.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.fee.entity.CalculationMethod;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.fee.entity.FeePeriodStatus;
import com.bluemoon.modules.fee.entity.FeePeriodType;
import com.bluemoon.modules.fee.entity.FeeType;
import com.bluemoon.modules.fee.repository.FeePeriodRepository;
import com.bluemoon.modules.fee.repository.FeeTypeRepository;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.invoice.entity.Invoice;
import com.bluemoon.modules.invoice.entity.InvoiceItem;
import com.bluemoon.modules.invoice.entity.InvoiceStatus;
import com.bluemoon.modules.invoice.repository.InvoiceItemRepository;
import com.bluemoon.modules.invoice.repository.InvoiceRepository;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.utility.dto.ConfirmUtilityReadingsRequest;
import com.bluemoon.modules.utility.dto.ConfirmUtilityReadingsResponse;
import com.bluemoon.modules.utility.dto.UtilityPreviewResponse;
import com.bluemoon.modules.utility.dto.UtilityReadingRowResponse;
import com.bluemoon.modules.utility.dto.UtilityTierBreakdown;
import com.bluemoon.modules.utility.entity.UtilityMeterReading;
import com.bluemoon.modules.utility.entity.UtilityTariff;
import com.bluemoon.modules.utility.entity.UtilityType;
import com.bluemoon.modules.utility.repository.UtilityMeterReadingRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UtilityMeterReadingService {
    public static final List<String> TEMPLATE_HEADERS = List.of(
            "Mã căn",
            "Chủ hộ hiện tại",
            "Chỉ số điện cũ",
            "Chỉ số điện mới",
            "Thay đồng hồ điện (0/1)",
            "Chỉ số nước cũ",
            "Chỉ số nước mới",
            "Thay đồng hồ nước (0/1)",
            "Ghi chú");

    private static final BigDecimal SPIKE_MULTIPLIER = new BigDecimal("3");
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final FeePeriodRepository periods;
    private final FeeTypeRepository feeTypes;
    private final ApartmentRepository apartments;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final UserRepository users;
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository invoiceItems;
    private final UtilityMeterReadingRepository readings;
    private final UtilityCalculationService calculator;
    private final AdminWriteGuard guard;
    private final ObjectMapper mapper;
    private final EntityManager em;

    public UtilityMeterReadingService(
            FeePeriodRepository periods,
            FeeTypeRepository feeTypes,
            ApartmentRepository apartments,
            HouseholdRepository households,
            ResidentRepository residents,
            UserRepository users,
            InvoiceRepository invoices,
            InvoiceItemRepository invoiceItems,
            UtilityMeterReadingRepository readings,
            UtilityCalculationService calculator,
            AdminWriteGuard guard,
            ObjectMapper mapper,
            EntityManager em) {
        this.periods = periods;
        this.feeTypes = feeTypes;
        this.apartments = apartments;
        this.households = households;
        this.residents = residents;
        this.users = users;
        this.invoices = invoices;
        this.invoiceItems = invoiceItems;
        this.readings = readings;
        this.calculator = calculator;
        this.guard = guard;
        this.mapper = mapper;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public List<UtilityReadingRowResponse> listForPeriod(SessionUser actor, Long periodId) {
        guard.authorizeManagementRead(actor, "Không có quyền xem chỉ số điện, nước");
        requirePeriod(periodId);

        List<UtilityMeterReading> rows = readings.findAllForPeriod(periodId);
        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> hhIds = rows.stream().map(r -> r.getHousehold().getId()).distinct().toList();
        Map<Long, String> heads = loadHeadNames(hhIds);

        List<Invoice> periodInvoices = em.createQuery(
                        "select i from Invoice i where i.feePeriod.id = :pid", Invoice.class)
                .setParameter("pid", periodId)
                .getResultList();
        Map<Long, Invoice> invoiceByHh = new HashMap<>();
        List<Long> invIds = new ArrayList<>();
        for (Invoice inv : periodInvoices) {
            invoiceByHh.put(inv.getHousehold().getId(), inv);
            invIds.add(inv.getId());
        }

        Map<String, InvoiceItem> meterItems = new HashMap<>();
        if (!invIds.isEmpty()) {
            List<InvoiceItem> items = em.createQuery(
                            "select x from InvoiceItem x join fetch x.feeType ft "
                                    + "where x.invoice.id in :ids and x.calculationMethodSnapshot = :method",
                            InvoiceItem.class)
                    .setParameter("ids", invIds)
                    .setParameter("method", CalculationMethod.BY_METER)
                    .getResultList();
            for (InvoiceItem item : items) {
                meterItems.put(item.getInvoice().getId() + ":" + item.getFeeType().getCode(), item);
            }
        }

        List<UtilityReadingRowResponse> result = new ArrayList<>(rows.size());
        for (UtilityMeterReading r : rows) {
            Invoice inv = invoiceByHh.get(r.getHousehold().getId());
            InvoiceItem item = inv == null ? null : meterItems.get(inv.getId() + ":" + r.getUtilityType().feeCode());
            UtilityTierBreakdown breakdown = parseBreakdown(item == null ? null : item.getTierBreakdownJson());
            BigDecimal amount = item != null ? item.getAmount() : (breakdown != null ? breakdown.totalAmount() : null);
            result.add(new UtilityReadingRowResponse(
                    r.getId().toString(),
                    r.getApartment().getId().toString(),
                    r.getApartment().getCode(),
                    r.getHousehold().getId().toString(),
                    heads.getOrDefault(r.getHousehold().getId(), inv != null ? inv.getPayerNameSnapshot() : ""),
                    r.getUtilityType(),
                    r.getPreviousReading(),
                    r.getCurrentReading(),
                    r.getConsumption(),
                    r.isMeterReset(),
                    r.getNote(),
                    r.getRecordedAt(),
                    inv == null ? null : inv.getId().toString(),
                    inv == null ? null : inv.getStatus().name(),
                    amount,
                    breakdown));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public byte[] generateTemplate(SessionUser actor, Long periodId) {
        guard.authorizeManagementRead(actor, "Không có quyền tải file mẫu chỉ số điện, nước");
        FeePeriod period = requirePeriod(periodId);

        List<Household> activeHouseholds = em.createQuery(
                        "select h from Household h join fetch h.apartment a "
                                + "where h.moveOutDate is null order by a.code asc",
                        Household.class)
                .getResultList();
        List<Long> hhIds = activeHouseholds.stream().map(Household::getId).toList();
        Map<Long, String> heads = loadHeadNames(hhIds);
        Map<String, UtilityMeterReading> prior = loadLatestPriorReadings(period);

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("ChiSoDienNuoc");
            sheet.createFreezePane(0, 1);

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            CellStyle numberStyle = workbook.createCellStyle();
            DataFormat df = workbook.createDataFormat();
            numberStyle.setDataFormat(df.getFormat("0.##"));

            Row header = sheet.createRow(0);
            for (int c = 0; c < TEMPLATE_HEADERS.size(); c++) {
                Cell cell = header.createCell(c);
                cell.setCellValue(TEMPLATE_HEADERS.get(c));
                cell.setCellStyle(headerStyle);
            }

            int rIdx = 1;
            for (Household h : activeHouseholds) {
                Apartment apt = h.getApartment();
                Row row = sheet.createRow(rIdx++);
                row.createCell(0).setCellValue(apt.getCode());
                row.createCell(1).setCellValue(heads.getOrDefault(h.getId(), ""));

                UtilityMeterReading prevElec = prior.get(apt.getId() + ":" + UtilityType.ELECTRICITY.name());
                Cell elecPrevCell = row.createCell(2);
                elecPrevCell.setCellValue(prevElec == null ? 0.0 : prevElec.getCurrentReading().doubleValue());
                elecPrevCell.setCellStyle(numberStyle);

                row.createCell(3); // Chỉ số điện mới (để trống cho nhân viên nhập)
                row.createCell(4).setCellValue(0);

                UtilityMeterReading prevWater = prior.get(apt.getId() + ":" + UtilityType.WATER.name());
                Cell waterPrevCell = row.createCell(5);
                waterPrevCell.setCellValue(prevWater == null ? 0.0 : prevWater.getCurrentReading().doubleValue());
                waterPrevCell.setCellStyle(numberStyle);

                row.createCell(6); // Chỉ số nước mới
                row.createCell(7).setCellValue(0);
                row.createCell(8).setCellValue("");
            }

            for (int c = 0; c < TEMPLATE_HEADERS.size(); c++) {
                sheet.autoSizeColumn(c);
                int width = Math.max(sheet.getColumnWidth(c) + 512, 3600);
                sheet.setColumnWidth(c, Math.min(width, 12000));
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không tạo được file Excel mẫu", ex);
        }
    }

    @Transactional(readOnly = true)
    public UtilityPreviewResponse preview(SessionUser actor, Long periodId, MultipartFile file) {
        guard.authorizeManagementRead(actor, "Chỉ quản trị viên hoặc nhân viên được nhập chỉ số điện, nước");
        FeePeriod period = requirePeriod(periodId);
        if (period.getPeriodType() == FeePeriodType.SPECIAL) {
            throw new BusinessException(HttpStatus.CONFLICT, "UTILITY_NOT_SUPPORTED_IN_SPECIAL_PERIOD",
                    "Đợt thu riêng không sử dụng chỉ số Điện – Nước bậc thang", Map.of());
        }
        if (period.getStatus() != FeePeriodStatus.OPEN) {
            throw new BusinessException(HttpStatus.CONFLICT, "FEE_PERIOD_CLOSED", "Đợt thu đã kết thúc, không thể nhập chỉ số", Map.of());
        }
        if (file == null || file.isEmpty()) {
            throw QueryUtils.invalid("file", "Vui lòng chọn file Excel (.xlsx)");
        }

        List<UtilityPreviewResponse.RowIssue> errors = new ArrayList<>();
        List<UtilityPreviewResponse.RowIssue> warnings = new ArrayList<>();
        List<UtilityPreviewResponse.PreviewRow> previewRows = new ArrayList<>();

        Map<String, Apartment> aptByCode = new HashMap<>();
        for (Apartment a : apartments.findAll()) {
            if (a.getCode() != null) {
                aptByCode.put(a.getCode().strip().toUpperCase(Locale.ROOT), a);
            }
        }
        Map<String, UtilityMeterReading> prior = loadLatestPriorReadings(period);
        LocalDate tariffDate = LocalDate.now(VIETNAM_ZONE);
        List<UtilityTariff> elecTiers = calculator.activeTiers(UtilityType.ELECTRICITY, tariffDate);
        List<UtilityTariff> waterTiers = calculator.activeTiers(UtilityType.WATER, tariffDate);

        Map<Long, Household> activeByApt = new HashMap<>();
        for (Household h : em.createQuery(
                        "select h from Household h join fetch h.apartment where h.moveOutDate is null", Household.class)
                .getResultList()) {
            activeByApt.put(h.getApartment().getId(), h);
        }
        Map<Long, Invoice> existingInvByApt = new HashMap<>();
        for (Invoice inv : em.createQuery(
                        "select i from Invoice i join fetch i.household where i.feePeriod.id = :pid", Invoice.class)
                .setParameter("pid", periodId)
                .getResultList()) {
            existingInvByApt.putIfAbsent(inv.getApartment().getId(), inv);
        }

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) {
                errors.add(new UtilityPreviewResponse.RowIssue(1, "", "File Excel không có sheet nào"));
                return invalidPreview(errors, warnings);
            }
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (!validateHeaders(headerRow)) {
                errors.add(new UtilityPreviewResponse.RowIssue(
                        1,
                        "",
                        "Cấu trúc cột không hợp lệ. Vui lòng dùng đúng file mẫu 9 cột: "
                                + String.join(" | ", TEMPLATE_HEADERS)));
                return invalidPreview(errors, warnings);
            }

            Set<String> seenCodes = new HashSet<>();
            int dataRowCount = 0;

            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) {
                    continue;
                }
                dataRowCount++;
                int excelRowNum = r + 1;
                String aptCodeRaw = cellText(row.getCell(0));
                String aptCode = aptCodeRaw == null ? "" : aptCodeRaw.strip().toUpperCase(Locale.ROOT);
                if (aptCode.isEmpty()) {
                    errors.add(new UtilityPreviewResponse.RowIssue(excelRowNum, "", "Dòng " + excelRowNum + ": Thiếu mã căn hộ"));
                    continue;
                }
                if (!seenCodes.add(aptCode)) {
                    errors.add(new UtilityPreviewResponse.RowIssue(excelRowNum, aptCode, "Dòng " + excelRowNum + ": Mã căn '" + aptCode + "' bị trùng lặp trong file"));
                    continue;
                }
                Apartment apt = aptByCode.get(aptCode);
                if (apt == null) {
                    errors.add(new UtilityPreviewResponse.RowIssue(excelRowNum, aptCode, "Dòng " + excelRowNum + ": Mã căn '" + aptCode + "' không tồn tại"));
                    continue;
                }

                Invoice existingInv = existingInvByApt.get(apt.getId());
                Household household = existingInv != null
                        ? existingInv.getHousehold()
                        : resolveHouseholdForPeriod(apt.getId(), period, activeByApt);
                if (household == null) {
                    errors.add(new UtilityPreviewResponse.RowIssue(excelRowNum, apt.getCode(),
                            "Dòng " + excelRowNum + ": Căn hộ '" + apt.getCode() + "' chưa có hộ cư trú để lập hóa đơn"));
                    continue;
                }
                if (existingInv != null && existingInv.getStatus() == InvoiceStatus.PAID) {
                    errors.add(new UtilityPreviewResponse.RowIssue(excelRowNum, apt.getCode(),
                            "Dòng " + excelRowNum + ": Hóa đơn căn '" + apt.getCode() + "' của kỳ này đã thanh toán, không được ghi đè chỉ số"));
                    continue;
                }

                List<String> rowErrors = new ArrayList<>();
                BigDecimal elecPrev = parseReading(row.getCell(2), "Chỉ số điện cũ", excelRowNum, rowErrors);
                BigDecimal elecCurr = parseReading(row.getCell(3), "Chỉ số điện mới", excelRowNum, rowErrors);
                Boolean elecReset = parseFlag(row.getCell(4), "Thay đồng hồ điện", excelRowNum, rowErrors);
                BigDecimal waterPrev = parseReading(row.getCell(5), "Chỉ số nước cũ", excelRowNum, rowErrors);
                BigDecimal waterCurr = parseReading(row.getCell(6), "Chỉ số nước mới", excelRowNum, rowErrors);
                Boolean waterReset = parseFlag(row.getCell(7), "Thay đồng hồ nước", excelRowNum, rowErrors);
                String note = cellText(row.getCell(8));
                if (note != null && note.length() > 255) {
                    rowErrors.add("Dòng " + excelRowNum + ": Ghi chú tối đa 255 ký tự");
                }

                if (elecPrev != null && elecCurr != null && elecReset != null && !elecReset && elecCurr.compareTo(elecPrev) < 0) {
                    rowErrors.add("Dòng " + excelRowNum + ": Chỉ số điện mới (" + elecCurr.toPlainString()
                            + ") nhỏ hơn chỉ số cũ (" + elecPrev.toPlainString() + ") khi chưa đánh dấu thay đồng hồ (1)");
                }
                if (waterPrev != null && waterCurr != null && waterReset != null && !waterReset && waterCurr.compareTo(waterPrev) < 0) {
                    rowErrors.add("Dòng " + excelRowNum + ": Chỉ số nước mới (" + waterCurr.toPlainString()
                            + ") nhỏ hơn chỉ số cũ (" + waterPrev.toPlainString() + ") khi chưa đánh dấu thay đồng hồ (1)");
                }

                if (!rowErrors.isEmpty()) {
                    for (String msg : rowErrors) {
                        errors.add(new UtilityPreviewResponse.RowIssue(excelRowNum, apt.getCode(), msg));
                    }
                    continue;
                }

                UtilityTierBreakdown elecBreakdown = calculator.calculate(
                        UtilityType.ELECTRICITY, elecPrev, elecCurr, elecReset, elecTiers);
                UtilityTierBreakdown waterBreakdown = calculator.calculate(
                        UtilityType.WATER, waterPrev, waterCurr, waterReset, waterTiers);

                checkSpikeWarning(warnings, excelRowNum, apt.getCode(), "điện",
                        elecBreakdown.consumption(), prior.get(apt.getId() + ":" + UtilityType.ELECTRICITY.name()));
                checkSpikeWarning(warnings, excelRowNum, apt.getCode(), "nước",
                        waterBreakdown.consumption(), prior.get(apt.getId() + ":" + UtilityType.WATER.name()));

                String headName = resolveHeadName(household);
                previewRows.add(new UtilityPreviewResponse.PreviewRow(
                        excelRowNum,
                        apt.getId().toString(),
                        apt.getCode(),
                        household.getId().toString(),
                        headName,
                        elecBreakdown.previousReading(),
                        elecBreakdown.currentReading(),
                        elecBreakdown.consumption(),
                        elecReset,
                        elecBreakdown.totalAmount(),
                        elecBreakdown,
                        waterBreakdown.previousReading(),
                        waterBreakdown.currentReading(),
                        waterBreakdown.consumption(),
                        waterReset,
                        waterBreakdown.totalAmount(),
                        waterBreakdown,
                        elecBreakdown.totalAmount().add(waterBreakdown.totalAmount()),
                        note == null || note.isBlank() ? null : note.strip()));
            }

            if (dataRowCount == 0 && errors.isEmpty()) {
                errors.add(new UtilityPreviewResponse.RowIssue(2, "", "Dòng 2: File Excel chưa có dòng dữ liệu nào"));
            }
        } catch (BusinessException | DataAccessException ex) {
            throw ex;
        } catch (Exception ex) {
            errors.add(new UtilityPreviewResponse.RowIssue(1, "", "Dòng 1: Không đọc được định dạng file Excel (.xlsx) hợp lệ"));
        }

        if (!errors.isEmpty()) {
            return invalidPreview(errors, warnings);
        }

        BigDecimal totalElec = previewRows.stream()
                .map(UtilityPreviewResponse.PreviewRow::electricityAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalWater = previewRows.stream()
                .map(UtilityPreviewResponse.PreviewRow::waterAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new UtilityPreviewResponse(
                true,
                List.of(),
                warnings,
                previewRows,
                totalElec,
                totalWater,
                totalElec.add(totalWater));
    }

    @Transactional
    public ConfirmUtilityReadingsResponse confirm(
            SessionUser actor, Long periodId, ConfirmUtilityReadingsRequest body) {
        guard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được lưu chỉ số điện, nước");
        if (body == null || body.rows() == null || body.rows().isEmpty()) {
            throw QueryUtils.invalid("rows", "Danh sách chỉ số xác nhận không được để trống");
        }

        FeePeriod period = periods.findLockedById(periodId).orElseThrow(() -> new BusinessException(
                HttpStatus.NOT_FOUND, "FEE_PERIOD_NOT_FOUND", "Không tìm thấy đợt thu phí", Map.of()));
        em.refresh(period, LockModeType.PESSIMISTIC_WRITE);
        if (period.getPeriodType() == FeePeriodType.SPECIAL) {
            throw new BusinessException(HttpStatus.CONFLICT, "UTILITY_NOT_SUPPORTED_IN_SPECIAL_PERIOD",
                    "Đợt thu riêng không sử dụng chỉ số Điện – Nước bậc thang", Map.of());
        }
        if (period.getStatus() != FeePeriodStatus.OPEN) {
            throw new BusinessException(
                    HttpStatus.CONFLICT, "FEE_PERIOD_CLOSED", "Đợt thu đã kết thúc, không thể cập nhật chỉ số", Map.of());
        }

        FeeType elecFeeType = feeTypes.findByCode(UtilityType.ELECTRICITY.feeCode())
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "FEE_TYPE_MISSING", "Thiếu loại phí ELECTRICITY", Map.of()));
        FeeType waterFeeType = feeTypes.findByCode(UtilityType.WATER.feeCode())
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "FEE_TYPE_MISSING", "Thiếu loại phí WATER", Map.of()));

        LocalDate today = LocalDate.now(VIETNAM_ZONE);
        List<UtilityTariff> elecTiers = calculator.activeTiers(UtilityType.ELECTRICITY, today);
        List<UtilityTariff> waterTiers = calculator.activeTiers(UtilityType.WATER, today);
        UserAccount actorUser = users.getReferenceById(actor.id());
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        Map<String, Apartment> aptByCode = new HashMap<>();
        for (Apartment a : apartments.findAll()) {
            if (a.getCode() != null) {
                aptByCode.put(a.getCode().strip().toUpperCase(Locale.ROOT), a);
            }
        }

        Set<String> seenCodes = new HashSet<>();
        int createdInvoices = 0;
        int updatedInvoices = 0;
        BigDecimal totalElectricity = BigDecimal.ZERO;
        BigDecimal totalWater = BigDecimal.ZERO;

        for (int i = 0; i < body.rows().size(); i++) {
            ConfirmUtilityReadingsRequest.RowInput row = body.rows().get(i);
            String aptCode = row.apartmentCode().strip().toUpperCase(Locale.ROOT);
            if (!seenCodes.add(aptCode)) {
                throw QueryUtils.invalid("rows[" + i + "].apartmentCode", "Mã căn '" + aptCode + "' bị trùng lặp");
            }
            Apartment apt = aptByCode.get(aptCode);
            if (apt == null) {
                throw QueryUtils.invalid("rows[" + i + "].apartmentCode", "Mã căn '" + aptCode + "' không tồn tại");
            }
            if (!row.electricityMeterReset() && row.electricityCurrent().compareTo(row.electricityPrevious()) < 0) {
                throw QueryUtils.invalid("rows[" + i + "].electricityCurrent",
                        "Căn " + apt.getCode() + ": chỉ số điện mới nhỏ hơn chỉ số cũ khi chưa bật thay đồng hồ");
            }
            if (!row.waterMeterReset() && row.waterCurrent().compareTo(row.waterPrevious()) < 0) {
                throw QueryUtils.invalid("rows[" + i + "].waterCurrent",
                        "Căn " + apt.getCode() + ": chỉ số nước mới nhỏ hơn chỉ số cũ khi chưa bật thay đồng hồ");
            }

            List<Invoice> aptInvoices = em.createQuery(
                            "select inv from Invoice inv where inv.apartment.id = :aid and inv.feePeriod.id = :pid order by inv.id asc",
                            Invoice.class)
                    .setParameter("aid", apt.getId())
                    .setParameter("pid", periodId)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .getResultList();

            Household targetHousehold;
            Invoice invoice;
            if (!aptInvoices.isEmpty()) {
                invoice = aptInvoices.stream()
                        .filter(inv -> inv.getStatus() == InvoiceStatus.PAID)
                        .findFirst()
                        .orElse(aptInvoices.get(0));
                if (invoice.getStatus() == InvoiceStatus.PAID) {
                    throw new BusinessException(
                            HttpStatus.CONFLICT,
                            "INVOICE_ALREADY_PAID",
                            "Căn hộ " + apt.getCode() + " đã thanh toán hóa đơn kỳ này, không thể ghi đè chỉ số điện/nước",
                            Map.of("apartmentCode", apt.getCode()));
                }
                targetHousehold = households.findByIdForUpdate(invoice.getHousehold().getId())
                        .orElseThrow();
            } else {
                Household resolved = resolveHouseholdForPeriod(apt.getId(), period, Map.of());
                if (resolved == null) {
                    throw new BusinessException(
                            HttpStatus.CONFLICT,
                            "HOUSEHOLD_NOT_FOUND",
                            "Căn hộ " + apt.getCode() + " chưa có hộ cư trú để lập hóa đơn",
                            Map.of("apartmentCode", apt.getCode()));
                }
                targetHousehold = households.findByIdForUpdate(resolved.getId()).orElseThrow();
                String payerName = resolveHeadName(targetHousehold);
                if (payerName.isBlank()) {
                    throw new BusinessException(
                            HttpStatus.CONFLICT,
                            "HOUSEHOLD_HEAD_MISSING",
                            "Hộ cư trú tại căn " + apt.getCode() + " chưa có thông tin chủ hộ",
                            Map.of("apartmentCode", apt.getCode()));
                }
                invoice = invoices.saveAndFlush(new Invoice(
                        "INV-" + UUID.randomUUID(),
                        apt,
                        targetHousehold,
                        period,
                        targetHousehold.getUser(),
                        apt.getCode(),
                        apt.getArea(),
                        payerName,
                        BigDecimal.ZERO,
                        actorUser,
                        now));
                createdInvoices++;
            }
            boolean existedBefore = aptInvoices.contains(invoice);

            String cleanNote = row.note() == null || row.note().isBlank() ? null : row.note().strip();
            UtilityTierBreakdown elecBreakdown = calculator.calculate(
                    UtilityType.ELECTRICITY, row.electricityPrevious(), row.electricityCurrent(),
                    row.electricityMeterReset(), elecTiers);
            UtilityTierBreakdown waterBreakdown = calculator.calculate(
                    UtilityType.WATER, row.waterPrevious(), row.waterCurrent(),
                    row.waterMeterReset(), waterTiers);

            upsertReading(period, apt, targetHousehold, UtilityType.ELECTRICITY,
                    elecBreakdown, row.electricityMeterReset(), cleanNote, actorUser, now);
            upsertReading(period, apt, targetHousehold, UtilityType.WATER,
                    waterBreakdown, row.waterMeterReset(), cleanNote, actorUser, now);

            upsertUtilityInvoiceItem(invoice, elecFeeType, UtilityType.ELECTRICITY, elecBreakdown);
            upsertUtilityInvoiceItem(invoice, waterFeeType, UtilityType.WATER, waterBreakdown);

            invoiceItems.flush();
            BigDecimal updatedTotal = invoiceItems.findByInvoiceIdOrderByIdAsc(invoice.getId()).stream()
                    .map(InvoiceItem::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            invoice.recalculateTotal(updatedTotal);
            invoices.saveAndFlush(invoice);
            if (existedBefore) {
                updatedInvoices++;
            }

            totalElectricity = totalElectricity.add(elecBreakdown.totalAmount());
            totalWater = totalWater.add(waterBreakdown.totalAmount());
        }

        return new ConfirmUtilityReadingsResponse(
                body.rows().size(),
                createdInvoices,
                updatedInvoices,
                totalElectricity,
                totalWater,
                listForPeriod(actor, periodId));
    }

    private void upsertReading(
            FeePeriod period,
            Apartment apt,
            Household household,
            UtilityType type,
            UtilityTierBreakdown breakdown,
            boolean meterReset,
            String note,
            UserAccount recordedBy,
            Instant recordedAt) {
        UtilityMeterReading entity = readings
                .findByFeePeriodIdAndApartmentIdAndUtilityType(period.getId(), apt.getId(), type)
                .orElse(null);
        if (entity == null) {
            readings.save(new UtilityMeterReading(
                    period,
                    apt,
                    household,
                    type,
                    breakdown.previousReading(),
                    breakdown.currentReading(),
                    breakdown.consumption(),
                    meterReset,
                    note,
                    recordedBy,
                    recordedAt));
        } else {
            entity.updateValues(
                    household,
                    breakdown.previousReading(),
                    breakdown.currentReading(),
                    breakdown.consumption(),
                    meterReset,
                    note,
                    recordedBy,
                    recordedAt);
            readings.save(entity);
        }
    }

    private void upsertUtilityInvoiceItem(
            Invoice invoice,
            FeeType feeType,
            UtilityType utilityType,
            UtilityTierBreakdown breakdown) {
        BigDecimal qty = breakdown.consumption().setScale(2, RoundingMode.HALF_UP);
        BigDecimal effectivePrice = qty.signum() > 0
                ? breakdown.totalAmount().divide(qty, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal amount = breakdown.totalAmount().setScale(0, RoundingMode.HALF_UP);
        String json = toJson(breakdown);

        InvoiceItem existing = invoiceItems.findByInvoiceIdAndFeeTypeId(invoice.getId(), feeType.getId()).orElse(null);
        if (existing == null) {
            invoiceItems.save(new InvoiceItem(
                    invoice,
                    feeType,
                    utilityType.displayName(),
                    utilityType.unit(),
                    invoice.getApartmentAreaSnapshot(),
                    effectivePrice,
                    amount,
                    CalculationMethod.BY_METER,
                    qty,
                    json));
        } else {
            existing.updateMeterSnapshot(utilityType.unit(), effectivePrice, qty, amount, json);
            invoiceItems.save(existing);
        }
    }

    private FeePeriod requirePeriod(Long periodId) {
        if (periodId == null || periodId <= 0) {
            throw QueryUtils.invalid("periodId", "ID đợt thu phí không hợp lệ");
        }
        return periods.findById(periodId).orElseThrow(() -> new BusinessException(
                HttpStatus.NOT_FOUND, "FEE_PERIOD_NOT_FOUND", "Không tìm thấy đợt thu phí", Map.of()));
    }

    private Map<String, UtilityMeterReading> loadLatestPriorReadings(FeePeriod period) {
        int monthIndex = period.getYear() * 12 + period.getMonth();
        Map<String, UtilityMeterReading> map = new HashMap<>();
        for (UtilityMeterReading r : readings.findPriorReadings(monthIndex, period.getId())) {
            String key = r.getApartment().getId() + ":" + r.getUtilityType().name();
            map.putIfAbsent(key, r);
        }
        return map;
    }

    private Map<Long, String> loadHeadNames(List<Long> householdIds) {
        if (householdIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<Resident>> byHh = new HashMap<>();
        for (Resident res : residents.findByHouseholdIdInOrderByIdAsc(householdIds)) {
            byHh.computeIfAbsent(res.getHousehold().getId(), k -> new ArrayList<>()).add(res);
        }
        Map<Long, String> names = new HashMap<>();
        for (Map.Entry<Long, List<Resident>> entry : byHh.entrySet()) {
            Resident head = entry.getValue().stream()
                    .filter(r -> r.isActive() && Resident.HEAD_RELATIONSHIP.equals(r.getRelationship()))
                    .findFirst()
                    .or(() -> entry.getValue().stream()
                            .filter(r -> Resident.HEAD_RELATIONSHIP.equals(r.getRelationship()))
                            .findFirst())
                    .or(() -> entry.getValue().stream().findFirst())
                    .orElse(null);
            if (head != null) {
                names.put(entry.getKey(), head.getFullName());
            }
        }
        return names;
    }

    private String resolveHeadName(Household household) {
        return residents.findFirstByHouseholdIdAndRelationshipAndActiveTrueOrderByIdAsc(
                        household.getId(), Resident.HEAD_RELATIONSHIP)
                .map(Resident::getFullName)
                .orElseGet(() -> residents.findByHouseholdIdOrderByActiveDescIdAsc(household.getId()).stream()
                        .filter(r -> Resident.HEAD_RELATIONSHIP.equals(r.getRelationship()))
                        .findFirst()
                        .map(Resident::getFullName)
                        .orElse(""));
    }

    private Household resolveHouseholdForPeriod(
            Long apartmentId, FeePeriod period, Map<Long, Household> preloadedActive) {
        Household active = preloadedActive.get(apartmentId);
        if (active == null) {
            active = households.findActiveByApartmentId(apartmentId).orElse(null);
        }
        if (active != null) {
            return active;
        }
        YearMonth ym = YearMonth.of(period.getYear(), period.getMonth());
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        return households.findHistoryByApartmentId(apartmentId).stream()
                .filter(h -> h.getMoveInDate() != null
                        && !h.getMoveInDate().isAfter(end)
                        && (h.getMoveOutDate() == null || !h.getMoveOutDate().isBefore(start)))
                .max(Comparator.comparing(Household::getMoveInDate).thenComparing(Household::getId))
                .orElse(null);
    }

    private static boolean validateHeaders(Row header) {
        if (header == null) {
            return false;
        }
        for (int c = 0; c < TEMPLATE_HEADERS.size(); c++) {
            String actual = normalizeHeader(cellText(header.getCell(c)));
            String expected = normalizeHeader(TEMPLATE_HEADERS.get(c));
            if (!Objects.equals(actual, expected)) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeHeader(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.strip().replaceAll("\\s+", " "), Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT);
    }

    private static boolean isRowEmpty(Row row) {
        if (row == null) return true;
        for (int c = 0; c < TEMPLATE_HEADERS.size(); c++) {
            String txt = cellText(row.getCell(c));
            if (txt != null && !txt.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static String cellText(Cell cell) {
        if (cell == null) return null;
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN -> Boolean.toString(cell.getBooleanCellValue());
            case FORMULA -> switch (cell.getCachedFormulaResultType()) {
                case NUMERIC -> BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
                case STRING -> cell.getStringCellValue();
                default -> "";
            };
            default -> "";
        };
    }

    private static BigDecimal parseReading(Cell cell, String label, int rowNumber, List<String> rowErrors) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            rowErrors.add("Dòng " + rowNumber + ": Thiếu giá trị '" + label + "'");
            return null;
        }
        try {
            BigDecimal val;
            if (cell.getCellType() == CellType.NUMERIC) {
                val = BigDecimal.valueOf(cell.getNumericCellValue());
            } else if (cell.getCellType() == CellType.STRING) {
                String raw = cell.getStringCellValue();
                if (raw == null || raw.isBlank()) {
                    rowErrors.add("Dòng " + rowNumber + ": Thiếu giá trị '" + label + "'");
                    return null;
                }
                val = new BigDecimal(raw.strip().replace(",", "."));
            } else if (cell.getCellType() == CellType.FORMULA && cell.getCachedFormulaResultType() == CellType.NUMERIC) {
                val = BigDecimal.valueOf(cell.getNumericCellValue());
            } else {
                rowErrors.add("Dòng " + rowNumber + ": '" + label + "' không phải định dạng số hợp lệ");
                return null;
            }
            val = val.stripTrailingZeros();
            if (val.signum() < 0) {
                rowErrors.add("Dòng " + rowNumber + ": '" + label + "' không được nhỏ hơn 0");
                return null;
            }
            if (val.scale() > 2) {
                val = val.setScale(2, RoundingMode.HALF_UP);
            } else {
                val = val.setScale(2, RoundingMode.UNNECESSARY);
            }
            if (val.precision() > 12) {
                rowErrors.add("Dòng " + rowNumber + ": '" + label + "' vượt quá giới hạn chỉ số");
                return null;
            }
            return val;
        } catch (NumberFormatException ex) {
            rowErrors.add("Dòng " + rowNumber + ": '" + label + "' chứa ký tự không phải số hợp lệ");
            return null;
        }
    }

    private static Boolean parseFlag(Cell cell, String label, int rowNumber, List<String> rowErrors) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return Boolean.FALSE;
        }
        String text = cellText(cell);
        if (text == null || text.isBlank() || "0".equals(text.strip())) {
            return Boolean.FALSE;
        }
        if ("1".equals(text.strip())) {
            return Boolean.TRUE;
        }
        rowErrors.add("Dòng " + rowNumber + ": Cột '" + label + "' chỉ chấp nhận giá trị 0 hoặc 1");
        return null;
    }

    private static void checkSpikeWarning(
            List<UtilityPreviewResponse.RowIssue> warnings,
            int rowNumber,
            String aptCode,
            String label,
            BigDecimal consumption,
            UtilityMeterReading prevReading) {
        if (consumption.signum() == 0) {
            warnings.add(new UtilityPreviewResponse.RowIssue(
                    rowNumber,
                    aptCode,
                    "Dòng " + rowNumber + " (" + aptCode + "): Sản lượng " + label + " bằng 0, vui lòng kiểm tra lại"));
            return;
        }
        if (prevReading != null && prevReading.getConsumption().signum() > 0) {
            BigDecimal threshold = prevReading.getConsumption().multiply(SPIKE_MULTIPLIER);
            if (consumption.compareTo(threshold) > 0) {
                warnings.add(new UtilityPreviewResponse.RowIssue(
                        rowNumber,
                        aptCode,
                        "Dòng " + rowNumber + " (" + aptCode + "): Sản lượng " + label + " (" + consumption.toPlainString()
                                + ") tăng hơn 300% so với kỳ trước (" + prevReading.getConsumption().toPlainString() + ")"));
            }
        }
    }

    private static UtilityPreviewResponse invalidPreview(
            List<UtilityPreviewResponse.RowIssue> errors,
            List<UtilityPreviewResponse.RowIssue> warnings) {
        return new UtilityPreviewResponse(
                false, errors, warnings, List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private String toJson(UtilityTierBreakdown breakdown) {
        try {
            return mapper.writeValueAsString(breakdown);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Không thể serialize chi tiết bậc thang", ex);
        }
    }

    private UtilityTierBreakdown parseBreakdown(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(json, UtilityTierBreakdown.class);
        } catch (Exception ex) {
            return null;
        }
    }
}
