package elec5619_lab07_group02.bookStore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.dto.request.BookReturnRequest;
import elec5619_lab07_group02.bookStore.dto.response.BookReturnResponse;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository.Line;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository.OrderPayment;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository.ReturnRefund;

@Service
public class BookReturnService {
    private final BookReturnRepository returns;
    private final StripeGateway stripe;
    private final Clock clock;

    public BookReturnService(BookReturnRepository returns, StripeGateway stripe, Clock clock) {
        this.returns = returns;
        this.stripe = stripe;
        this.clock = clock;
    }

    /** A week is seven elapsed 24-hour days; any fractional week rounds up. */
    public static long borrowedWeeks(Instant borrowedAt, Instant returnedAt) {
        if (borrowedAt == null || returnedAt.isBefore(borrowedAt)) {
            throw conflict("The borrowing start time is missing or later than the return time.");
        }
        Duration elapsed = Duration.between(borrowedAt, returnedAt);
        long weeks = elapsed.getSeconds() / 604800;
        return elapsed.getSeconds() % 604800 != 0 || elapsed.getNano() != 0 ? weeks + 1 : weeks;
    }

    public static BigDecimal refundAmount(BigDecimal bookPrice, BigDecimal rentPrice, long weeks) {
        if (bookPrice == null || rentPrice == null || bookPrice.signum() < 0 || rentPrice.signum() < 0 || weeks < 0) {
            throw conflict("The paid book price or weekly borrowing price is missing or invalid.");
        }
        return bookPrice.subtract(rentPrice.multiply(BigDecimal.valueOf(weeks)))
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.UNNECESSARY);
    }

    @Transactional(readOnly = true)
    public BookReturnResponse preview(long orderId, BookReturnRequest request) {
        return prepare(orderId, request, false).response();
    }

    /** Order/copy locks, inventory changes and refund queue inserts commit together. */
    @Transactional
    public BookReturnResponse confirm(long orderId, long adminId, BookReturnRequest request) {
        Prepared prepared = prepare(orderId, request, true);
        BigDecimal expected = request.expectedRefundAmount();
        if (expected == null || expected.signum() < 0 || expected.stripTrailingZeros().scale() > 2) {
            throw badRequest("Confirm the server-calculated refund amount before returning books.");
        }
        if (expected.compareTo(prepared.response().totalRefundAmount()) != 0) {
            throw conflict("The refund amount has changed. Preview the return again before confirming.");
        }
        long newRefund = prepared.newReturns().stream().mapToLong(ReturnRefund::refundCents).reduce(0, Math::addExact);
        if (newRefund > 0) {
            stripe.requireConfigured();
            long reserved = returns.reservedRefundCents(orderId);
            if (prepared.order().amount() == null || Math.addExact(reserved, newRefund) > prepared.order().amount()) {
                throw conflict("The requested refunds exceed the amount paid for this order.");
            }
        }
        for (var returned : prepared.newReturns()) returns.record(returned, adminId);
        return prepared.response();
    }

    @Transactional(readOnly = true)
    public BookReturnResponse history(long orderId) {
        returns.order(orderId, false).orElseThrow(() -> notFound("Order not found."));
        var recorded = returns.forOrder(orderId);
        if (recorded.isEmpty()) return new BookReturnResponse(orderId, Instant.now(clock), new BigDecimal("0.00"), List.of());
        var lines = returns.lines(orderId, recorded.stream().map(ReturnRefund::bookCopyId).toList(), false);
        var items = recorded.stream().map(r -> item(lines.stream()
                .filter(line -> line.bookCopyId() == r.bookCopyId()).findFirst().orElseThrow(), r, true)).toList();
        return response(orderId, Instant.now(clock), items);
    }

    private record Prepared(OrderPayment order, List<ReturnRefund> newReturns, BookReturnResponse response) {}

    private Prepared prepare(long orderId, BookReturnRequest request, boolean lock) {
        if (orderId <= 0 || request == null || request.bookCopyIds() == null || request.bookCopyIds().isEmpty()
                || request.bookCopyIds().size() > 100 || request.bookCopyIds().stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(request.bookCopyIds()).size() != request.bookCopyIds().size()) {
            throw badRequest("Provide 1–100 distinct, positive book copy IDs belonging to this order.");
        }
        var order = returns.order(orderId, lock).orElseThrow(() -> notFound("Order not found."));
        if (!List.of("PAID", "COMPLETED").contains(order.orderStatus())) {
            throw conflict("Only paid orders can have books returned.");
        }
        var lines = returns.lines(orderId, request.bookCopyIds().stream().sorted().toList(), lock);
        if (lines.size() != request.bookCopyIds().size()) throw notFound("A selected copy does not belong to this order.");
        Instant now = Instant.now(clock);
        var items = new ArrayList<BookReturnResponse.Item>();
        var newReturns = new ArrayList<ReturnRefund>();
        for (var line : lines) {
            if (!"borrow".equals(line.mode())) throw conflict("Only borrowed books can be returned through Book Return.");
            var recorded = returns.find(orderId, line.bookCopyId());
            if (recorded.isPresent()) {
                // Repeated requests return the original result, even after the copy is borrowed again.
                items.add(item(line, recorded.get(), true));
                continue;
            }
            if (line.returnTime() != null) throw conflict("This copy already has a return recorded and needs review.");
            Instant started = order.paidAt() != null ? order.paidAt() : order.createdAt();
            long weeks = borrowedWeeks(started, now);
            BigDecimal amount = refundAmount(line.bookPrice(), line.rentPrice(), weeks);
            if (amount.signum() > 0) validatePayment(order);
            var returned = new ReturnRefund(UUID.randomUUID(), orderId, line.bookCopyId(), started, now,
                    line.bookPrice(), line.rentPrice(), weeks, amount.movePointRight(2).longValueExact(), order.currency(),
                    order.chargeId(), null, amount.signum() > 0 ? "REQUESTED" : "NO_REFUND", 0, now);
            newReturns.add(returned);
            items.add(item(line, returned, lock));
        }
        return new Prepared(order, newReturns, response(orderId, now, items));
    }

    private void validatePayment(OrderPayment order) {
        if (!"SUCCEEDED".equals(order.paymentStatus()) || order.chargeId() == null || !order.chargeId().startsWith("ch_")
                || order.amount() == null || order.amount() <= 0 || order.paidAt() == null
                || !"aud".equals(order.currency()) || order.livemode() == null || order.livemode() != stripe.live()) {
            throw conflict("This order has no matching verified Stripe payment available for an automatic refund.");
        }
    }

    private static BookReturnResponse.Item item(Line line, ReturnRefund r, boolean recorded) {
        return new BookReturnResponse.Item(r.bookCopyId(), line.title(), line.isbn13(), r.borrowedAt(),
                recorded ? r.returnedAt() : null, r.bookPrice(), r.rentPrice(), r.weeks(),
                BigDecimal.valueOf(r.refundCents(), 2), recorded ? r.status() : "PREVIEW", recorded ? r.id() : null);
    }

    private static BookReturnResponse response(long orderId, Instant now, List<BookReturnResponse.Item> items) {
        var total = items.stream().map(BookReturnResponse.Item::refundAmount).reduce(new BigDecimal("0.00"), BigDecimal::add);
        return new BookReturnResponse(orderId, now, total, items);
    }

    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private static ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private static ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
