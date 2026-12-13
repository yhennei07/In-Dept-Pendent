package com.talaan.ledger.service;

import com.talaan.ledger.dao.BorrowerDAO;
import com.talaan.ledger.dao.InstallmentDAO;
import com.talaan.ledger.dao.LoanDAO;
import com.talaan.ledger.dao.PaymentAllocationDAO;
import com.talaan.ledger.dao.PaymentDAO;
import com.talaan.ledger.dao.UserDAO;
import com.talaan.ledger.model.Borrower;
import com.talaan.ledger.model.Installment;
import com.talaan.ledger.model.Loan;
import com.talaan.ledger.model.Payment;
import com.talaan.ledger.model.PaymentAllocation;
import com.talaan.ledger.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LedgerService {

    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final int TL_ID_OFFSET = 1000;

    private final UserDAO userDAO;
    private final BorrowerDAO borrowerDAO;
    private final LoanDAO loanDAO;
    private final InstallmentDAO installmentDAO;
    private final PaymentDAO paymentDAO;
    private final PaymentAllocationDAO paymentAllocationDAO;

    // In-memory per-user tracking (resets on application restart).
    private final Map<Long, AtomicLong> revisions = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, Object>> lastActions = new ConcurrentHashMap<>();
    private final Map<Long, UndoableAction> undoStacks = new ConcurrentHashMap<>();

    public LedgerService(UserDAO userDAO, BorrowerDAO borrowerDAO, LoanDAO loanDAO,
                          InstallmentDAO installmentDAO, PaymentDAO paymentDAO,
                          PaymentAllocationDAO paymentAllocationDAO) {
        this.userDAO = userDAO;
        this.borrowerDAO = borrowerDAO;
        this.loanDAO = loanDAO;
        this.installmentDAO = installmentDAO;
        this.paymentDAO = paymentDAO;
        this.paymentAllocationDAO = paymentAllocationDAO;
    }

    // ======================================================================
    // GET /api/ledger
    // ======================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> getLedger(String username) {
        Long userId = requireUserId(username);
        return buildSnapshot(userId);
    }

    private Map<String, Object> buildSnapshot(Long userId) {
        List<Loan> loans = loanDAO.findByUserId(userId);
        long currentRevision = currentRevision(userId);

        List<Map<String, Object>> loanJsonList = new ArrayList<>();
        for (Loan loan : loans) {
            loanJsonList.add(toLoanJson(loan, currentRevision));
        }

        Long maxLoanId = loanDAO.findMaxLoanId();
        long nextId = (maxLoanId != null) ? (TL_ID_OFFSET + maxLoanId + 1) : (TL_ID_OFFSET + 1);

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("revision", currentRevision);
        snapshot.put("nextId", nextId);
        snapshot.put("lastAction", lastActions.get(userId));
        snapshot.put("loans", loanJsonList);
        return snapshot;
    }

    private Map<String, Object> toLoanJson(Loan loan, long currentRevision) {
        Borrower borrower = borrowerDAO.findById(loan.getBorrowerId()).orElse(null);

        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", formatLoanId(loan.getLoanId()));
        json.put("name", borrower != null ? borrower.getFullName() : null);
        json.put("barangay", borrower != null ? borrower.getBarangay() : null);
        json.put("contact", borrower != null ? borrower.getContactNumber() : null);
        json.put("principal", pesosToCentavos(loan.getPrincipal()));
        json.put("interest", percentToBasisPoints(loan.getInterestRate()));
        json.put("count", loan.getNumPayments());
        json.put("frequency", loan.getPaymentFrequency());
        json.put("start", loan.getLoanDate() != null ? loan.getLoanDate().format(ISO_DATE) : null);
        json.put("archived", loan.isArchived()
                ? (loan.getArchivedAt() != null ? loan.getArchivedAt().toLocalDate().format(ISO_DATE) : null)
                : null);
        json.put("revision", currentRevision);
        json.put("payments", buildPaymentsJson(loan.getLoanId()));
        return json;
    }

    private List<Map<String, Object>> buildPaymentsJson(Long loanId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Payment payment : paymentDAO.findByLoanId(loanId)) {
            if (PaymentDAO.isVoided(payment)) {
                continue;
            }
            Map<String, Object> paymentJson = new LinkedHashMap<>();
            paymentJson.put("date", payment.getPaymentDate() != null
                    ? payment.getPaymentDate().toLocalDate().format(ISO_DATE) : null);
            paymentJson.put("amount", pesosToCentavos(payment.getAmount()));
            paymentJson.put("method", payment.getRemarks());
            result.add(paymentJson);
        }
        return result;
    }

    // ======================================================================
    // POST /api/ledger/action
    // ======================================================================

    @Transactional
    public Map<String, Object> applyAction(String username, Map<String, Object> action) {
        Long userId = requireUserId(username);
        if (action == null || action.get("type") == null) {
            throw new IllegalArgumentException("action.type is required");
        }
        String type = String.valueOf(action.get("type"));

        switch (type) {
            case "add" -> doAdd(userId, action);
            case "edit" -> doEdit(userId, action);
            case "payment" -> doPayment(userId, action);
            case "archive" -> doArchive(userId, action);
            case "restore" -> doRestore(userId, action);
            case "undo" -> doUndo(userId);
            default -> throw new IllegalArgumentException("Unknown action type: " + type);
        }

        revisions.computeIfAbsent(userId, k -> new AtomicLong(0)).incrementAndGet();
        return buildSnapshot(userId);
    }

    // ---- add ----------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractFields(Map<String, Object> action) {
        Object fieldsObj = action.get("fields");
        if (fieldsObj instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return action;
    }

    private void doAdd(Long userId, Map<String, Object> action) {
        Map<String, Object> fields = extractFields(action);
        String name = requiredString(fields, "name");
        String barangay = optionalString(fields, "barangay");
        String contact = optionalString(fields, "contact");
        long principalCentavos = requiredLong(fields, "principal");
        long interestBasisPoints = requiredLong(fields, "interest");
        int count = (int) requiredLong(fields, "count");
        String frequency = requiredString(fields, "frequency");
        LocalDate start = LocalDate.parse(requiredString(fields, "start"), ISO_DATE);

        if (count <= 0) {
            throw new IllegalArgumentException("count must be greater than 0");
        }

        BigDecimal principal = centavosToPesos(principalCentavos);
        BigDecimal interestRate = basisPointsToPercent(interestBasisPoints);
        BigDecimal totalAmount = totalAmountFor(principal, interestRate);

        Long borrowerId = borrowerDAO.insert(userId, name, contact, null, barangay);

        List<ScheduleLine> schedule = buildSchedule(start, frequency, count, totalAmount);
        LocalDate finalDueDate = schedule.get(schedule.size() - 1).dueDate();

        Long loanId = loanDAO.insert(userId, borrowerId, principal, interestRate, totalAmount, start,
                finalDueDate, frequency, "ACTIVE", count);

        for (ScheduleLine line : schedule) {
            installmentDAO.insertAndReturnId(loanId, line.dueDate(), line.amountDue());
        }

        recordLastAction(userId, "add", loanId, null);
    }

    // ---- edit -----------------------------------------------------------

    private void doEdit(Long userId, Map<String, Object> action) {
        String rawId = requiredString(action, "id");
        Long loanId = parseLoanId(rawId);
        Loan loan = requireOwnedLoan(userId, loanId, rawId);
        Map<String, Object> fields = extractFields(action);

        String name = optionalString(fields, "name");
        String barangay = optionalString(fields, "barangay");
        String contact = optionalString(fields, "contact");
        if (name != null || barangay != null || contact != null) {
            Borrower borrower = borrowerDAO.findById(loan.getBorrowerId())
                    .orElseThrow(() -> new IllegalStateException("Borrower missing for loan " + loanId));
            borrowerDAO.updateDetails(
                    loan.getBorrowerId(),
                    name != null ? name : borrower.getFullName(),
                    contact != null ? contact : borrower.getContactNumber(),
                    barangay != null ? barangay : borrower.getBarangay()
            );
        }

        boolean hasPayments = !paymentDAO.findByLoanId(loanId).isEmpty();
        boolean wantsCoreEdit = fields.containsKey("principal") || fields.containsKey("interest")
                || fields.containsKey("count") || fields.containsKey("frequency") || fields.containsKey("start");

        if (wantsCoreEdit) {
            if (hasPayments) {
                throw new IllegalStateException(
                        "Cannot edit loan terms after payments exist for loan " + rawId);
            }

            BigDecimal principal = fields.containsKey("principal")
                    ? centavosToPesos(requiredLong(fields, "principal")) : loan.getPrincipal();
            BigDecimal interestRate = fields.containsKey("interest")
                    ? basisPointsToPercent(requiredLong(fields, "interest")) : loan.getInterestRate();
            int count = fields.containsKey("count") ? (int) requiredLong(fields, "count") : loan.getNumPayments();
            String frequency = fields.containsKey("frequency")
                    ? requiredString(fields, "frequency") : loan.getPaymentFrequency();
            LocalDate start = fields.containsKey("start")
                    ? LocalDate.parse(requiredString(fields, "start"), ISO_DATE) : loan.getLoanDate();

            BigDecimal totalAmount = totalAmountFor(principal, interestRate);
            List<ScheduleLine> schedule = buildSchedule(start, frequency, count, totalAmount);
            LocalDate finalDueDate = schedule.get(schedule.size() - 1).dueDate();

            applyScheduleInPlace(loanId, schedule);

            loanDAO.updateCoreFields(loanId, principal, interestRate, totalAmount, start, finalDueDate,
                    frequency, count);
        }

        recordLastAction(userId, "edit", loanId, null);
    }

    private void applyScheduleInPlace(Long loanId, List<ScheduleLine> newSchedule) {
        List<Installment> existing = installmentDAO.findByLoanId(loanId);
        existing.sort(Comparator.comparing((Installment i) -> i.getDueDate()).thenComparing(i -> i.getInstallmentId()));
        int i = 0;
        for (; i < newSchedule.size() && i < existing.size(); i++) {
            ScheduleLine line = newSchedule.get(i);
            installmentDAO.overwriteSchedule(existing.get(i).getInstallmentId(), line.dueDate(), line.amountDue());
        }
        for (; i < newSchedule.size(); i++) {
            ScheduleLine line = newSchedule.get(i);
            installmentDAO.insertAndReturnId(loanId, line.dueDate(), line.amountDue());
        }
        for (; i < existing.size(); i++) {
            installmentDAO.voidOut(existing.get(i).getInstallmentId());
        }
    }

    // ---- payment ----------------------------------------------------------

    private void doPayment(Long userId, Map<String, Object> action) {
        String rawId = requiredString(action, "id");
        Long loanId = parseLoanId(rawId);
        Loan loan = requireOwnedLoan(userId, loanId, rawId);

        long amountCentavos = requiredLong(action, "amount");
        String method = optionalString(action, "method");
        BigDecimal amount = centavosToPesos(amountCentavos);

        BigDecimal balanceBefore = outstandingBalance(loan);
        BigDecimal balanceAfter = balanceBefore.subtract(amount).max(BigDecimal.ZERO);

        Long paymentId = paymentDAO.insert(loanId, amount, LocalDateTime.now(), method, balanceAfter);

        allocatePayment(loanId, paymentId, amount);

        loanDAO.updateStatus(loanId, balanceAfter.compareTo(BigDecimal.ZERO) <= 0 ? "CLOSED" : "ACTIVE");

        recordLastAction(userId, "payment", loanId, paymentId);
    }

    private void allocatePayment(Long loanId, Long paymentId, BigDecimal amount) {
        BigDecimal remaining = amount;
        for (Installment installment : installmentDAO.findOutstandingByLoanId(loanId)) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal due = installment.getAmountDue().subtract(installment.getAmountPaid());
            if (due.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal allocation = remaining.min(due);
            BigDecimal newAmountPaid = installment.getAmountPaid().add(allocation);
            String newStatus = newAmountPaid.compareTo(installment.getAmountDue()) >= 0 ? "PAID" : "PARTIAL";

            installmentDAO.applyAllocation(installment.getInstallmentId(), newAmountPaid, newStatus);
            paymentAllocationDAO.insert(paymentId, installment.getInstallmentId(), allocation);

            remaining = remaining.subtract(allocation);
        }
    }

    private BigDecimal outstandingBalance(Loan loan) {
        List<Payment> payments = new ArrayList<>();
        for (Payment payment : paymentDAO.findByLoanId(loan.getLoanId())) {
            if (!PaymentDAO.isVoided(payment)) {
                payments.add(payment);
            }
        }
        payments.sort(Comparator.comparing((Payment p) -> p.getPaymentDate()));

        BigDecimal totalWithPenalty = loan.getTotalAmount();
        BigDecimal paid = BigDecimal.ZERO;
        LocalDate lastDueDate = loan.getDueDate();
        LocalDate cursorDate = lastDueDate;
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Manila"));

        for (Payment payment : payments) {
            LocalDate payDate = payment.getPaymentDate().toLocalDate();
            BigDecimal remainingBefore = totalWithPenalty.subtract(paid).max(BigDecimal.ZERO);
            if (lastDueDate != null && payDate.isAfter(cursorDate) && remainingBefore.compareTo(BigDecimal.ZERO) > 0) {
                long days = java.time.temporal.ChronoUnit.DAYS.between(cursorDate, payDate);
                BigDecimal penalty = remainingBefore
                        .multiply(new BigDecimal("0.01"))
                        .multiply(BigDecimal.valueOf(days))
                        .setScale(2, RoundingMode.HALF_UP);
                totalWithPenalty = totalWithPenalty.add(penalty);
                cursorDate = payDate;
            }
            paid = paid.add(payment.getAmount());
        }

        BigDecimal remainingBeforeToday = totalWithPenalty.subtract(paid).max(BigDecimal.ZERO);
        if (lastDueDate != null && today.isAfter(cursorDate) && remainingBeforeToday.compareTo(BigDecimal.ZERO) > 0) {
            long days = java.time.temporal.ChronoUnit.DAYS.between(cursorDate, today);
            BigDecimal penalty = remainingBeforeToday
                    .multiply(new BigDecimal("0.01"))
                    .multiply(BigDecimal.valueOf(days))
                    .setScale(2, RoundingMode.HALF_UP);
            totalWithPenalty = totalWithPenalty.add(penalty);
        }

        return totalWithPenalty.subtract(paid).max(BigDecimal.ZERO);
    }

    // ---- archive / restore ---------------------------------------

    private void doArchive(Long userId, Map<String, Object> action) {
        String rawId = requiredString(action, "id");
        Long loanId = parseLoanId(rawId);
        Loan loan = requireOwnedLoan(userId, loanId, rawId);

        borrowerDAO.archive(loan.getBorrowerId());
        loanDAO.archive(loanId);

        recordLastAction(userId, "archive", loanId, null);
    }

    private void doRestore(Long userId, Map<String, Object> action) {
        String rawId = requiredString(action, "id");
        Long loanId = parseLoanId(rawId);
        Loan loan = requireOwnedLoan(userId, loanId, rawId);

        borrowerDAO.restore(loan.getBorrowerId());
        loanDAO.restore(loanId);

        recordLastAction(userId, "restore", loanId, null);
    }

    // ---- undo ---------------------------------------------------------

    private void doUndo(Long userId) {
        UndoableAction toUndo = undoStacks.remove(userId);
        if (toUndo == null) {
            throw new IllegalStateException("Nothing to undo");
        }
        Loan loan = requireOwnedLoan(userId, toUndo.loanId(), formatLoanId(toUndo.loanId()));

        switch (toUndo.type()) {
            case "payment" -> undoPayment(toUndo.loanId(), toUndo.paymentId());
            case "archive" -> {
                borrowerDAO.restore(loan.getBorrowerId());
                loanDAO.restore(toUndo.loanId());
            }
            default -> throw new IllegalStateException("Cannot undo action of type: " + toUndo.type());
        }

        recordLastAction(userId, "undo", toUndo.loanId(), null);
    }

    private void undoPayment(Long loanId, Long paymentId) {
        Payment payment = paymentDAO.findById(paymentId)
                .orElseThrow(() -> new IllegalStateException("Payment to undo no longer exists: " + paymentId));

        for (PaymentAllocation allocation : paymentAllocationDAO.findByPaymentId(paymentId)) {
            installmentDAO.findByLoanId(loanId).stream()
                    .filter(i -> i.getInstallmentId().equals(allocation.getInstallmentId()))
                    .findFirst()
                    .ifPresent(installment -> {
                        BigDecimal revertedPaid = installment.getAmountPaid()
                                .subtract(allocation.getAmountAllocated())
                                .max(BigDecimal.ZERO);
                        String newStatus = revertedPaid.compareTo(BigDecimal.ZERO) <= 0 ? "UNPAID" : "PARTIAL";
                        installmentDAO.applyAllocation(installment.getInstallmentId(), revertedPaid, newStatus);
                    });
        }

        paymentDAO.markVoided(paymentId, payment.getRemarks());

        Loan loan = loanDAO.findById(loanId).orElseThrow();
        BigDecimal balanceAfter = outstandingBalance(loan);
        loanDAO.updateStatus(loanId, balanceAfter.compareTo(BigDecimal.ZERO) <= 0 ? "CLOSED" : "ACTIVE");
    }

    private void recordLastAction(Long userId, String type, Long loanId, Long paymentId) {
        Map<String, Object> descriptor = new LinkedHashMap<>();
        descriptor.put("type", type);
        descriptor.put("id", formatLoanId(loanId));
        descriptor.put("at", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        lastActions.put(userId, descriptor);

        if ("payment".equals(type) || "archive".equals(type)) {
            undoStacks.put(userId, new UndoableAction(type, loanId, paymentId));
        } else if (!"undo".equals(type)) {
            undoStacks.remove(userId);
        }
    }

    // ======================================================================
    // User scoping helpers
    // ======================================================================

    private Long requireUserId(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username is required");
        }
        User user = userDAO.findByUsername(username.trim())
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));
        return user.getId();
    }

    private Loan requireOwnedLoan(Long userId, Long loanId, String rawId) {
        Loan loan = loanDAO.findById(loanId)
                .orElseThrow(() -> new IllegalArgumentException("No such loan: " + rawId));
        if (!userId.equals(loan.getUserId())) {
            throw new IllegalArgumentException("No such loan: " + rawId);
        }
        return loan;
    }

    private long currentRevision(Long userId) {
        AtomicLong counter = revisions.get(userId);
        return counter != null ? counter.get() : 0L;
    }

    // ======================================================================
    // Schedule generation
    // ======================================================================

    private record ScheduleLine(LocalDate dueDate, BigDecimal amountDue) {
    }

    private List<ScheduleLine> buildSchedule(LocalDate start, String frequency, int count, BigDecimal totalAmount) {
        BigDecimal regular = totalAmount
                .divide(BigDecimal.valueOf(count), 0, RoundingMode.HALF_UP)
                .setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal finalInstallment = totalAmount.subtract(regular.multiply(BigDecimal.valueOf(count - 1)));

        List<ScheduleLine> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LocalDate dueDate = dueDateForInstallment(start, frequency, i);
            BigDecimal amount = (i == count - 1) ? finalInstallment : regular;
            lines.add(new ScheduleLine(dueDate, amount));
        }
        return lines;
    }

    private LocalDate dueDateForInstallment(LocalDate loanDate, String frequency, int installmentIndex) {
        return switch (frequency.toLowerCase()) {
            case "daily" -> loanDate.plusDays(installmentIndex);
            case "weekly" -> loanDate.plusWeeks(installmentIndex);
            case "fortnightly" -> loanDate.plusDays(15L * installmentIndex);
            case "monthly" -> loanDate.plusMonths(installmentIndex);
            default -> throw new IllegalArgumentException("Unknown payment_frequency: " + frequency);
        };
    }

    private BigDecimal totalAmountFor(BigDecimal principal, BigDecimal interestRatePercent) {
        BigDecimal multiplier = BigDecimal.ONE.add(interestRatePercent.divide(BigDecimal.valueOf(100), 10,
                RoundingMode.HALF_UP));
        return principal.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }

    // ======================================================================
    // Small helpers: money conversion, id formatting, request parsing
    // ======================================================================

    private String formatLoanId(Long loanId) {
        return loanId == null ? null : "TL-" + (TL_ID_OFFSET + loanId);
    }

    private Long parseLoanId(String tlId) {
        if (tlId == null || !tlId.startsWith("TL-")) {
            throw new IllegalArgumentException("Invalid loan id: " + tlId);
        }
        long numeric = Long.parseLong(tlId.substring(3));
        return numeric - TL_ID_OFFSET;
    }

    private BigDecimal centavosToPesos(long centavos) {
        return BigDecimal.valueOf(centavos).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private long pesosToCentavos(BigDecimal pesos) {
        return pesos == null ? 0L : pesos.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private BigDecimal basisPointsToPercent(long basisPoints) {
        return BigDecimal.valueOf(basisPoints).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private long percentToBasisPoints(BigDecimal percent) {
        return percent == null ? 0L : percent.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private String requiredString(Map<String, Object> action, String key) {
        Object value = action.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("Missing required field: " + key);
        }
        return String.valueOf(value);
    }

    private String optionalString(Map<String, Object> action, String key) {
        Object value = action.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private long requiredLong(Map<String, Object> action, String key) {
        Object value = action.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing required field: " + key);
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

    private record UndoableAction(String type, Long loanId, Long paymentId) {
    }
}
