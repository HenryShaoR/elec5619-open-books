package elec5619_lab07_group02.bookStore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.model.*;
import elec5619_lab07_group02.bookStore.repository.PaymentRepository;
import elec5619_lab07_group02.bookStore.repository.*;

@Service
public class CheckoutService {
    private final BookCopyRepository copies;
    private final OrdersRepository orders;
    private final OrderBooksRepository books;
    private final UserRepository users;
    private final PaymentRepository paymentRepository;
    private final String frontendBase;
    private final boolean live;

    public CheckoutService(BookCopyRepository copies, OrdersRepository orders, OrderBooksRepository books,
            UserRepository users, PaymentRepository paymentRepository,
            @Value("${app.frontend-base-url:http://localhost:5173}") String frontendBase,
            @Value("${app.stripe.livemode:false}") boolean live) {
        this.copies = copies; this.orders = orders; this.books = books; this.users = users;
        this.paymentRepository = paymentRepository; this.frontendBase = frontendBase; this.live = live;
    }

    /** Commit inventory and monetary snapshots before making any external call. */
    @Transactional
    public UUID reserve(Long buyerId, CheckoutRequest request, String key) {
        if (key == null || !key.matches("[A-Za-z0-9_-]{8,128}")) {
            throw new IllegalArgumentException("An Idempotency-Key of 8–128 letters, digits, underscores or hyphens is required");
        }
        validate(request);
        String hash = fingerprint(request);
        // Serialize requests from this buyer, including concurrent requests with different keys.
        User buyer = users.findByIdForUpdate(buyerId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (buyer.getStatus() != User.Status.ACTIVE) throw new IllegalArgumentException("User is not active");
        UUID existing = paymentRepository.existing(buyerId, key, hash);
        if (existing != null) return existing;

        // Lock all candidate copies once, in a globally consistent order across cart lines.
        List<BookCopy> candidates = copies.findAvailableForUpdate(request.items().stream()
                .map(CheckoutRequest.CheckoutItem::editionId).distinct().sorted().toList());
        var selected = new ArrayList<BookCopy>();
        var modes = new ArrayList<String>();
        var prices = new ArrayList<BigDecimal>();
        var selectedIds = new HashSet<Long>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var item : request.items()) {
            var valid = candidates.stream().filter(c -> c.getStatus() == BookCopy.Status.AVAILABLE)
                    .filter(c -> c.getEdition().getId().equals(item.editionId()) && c.isNew() == item.isNew())
                    .filter(c -> !selectedIds.contains(c.getId()))
                    .filter(c -> !"borrow".equals(item.mode()) || c.getRentPrice() != null)
                    .filter(c -> {
                        BigDecimal price = c.getBuyPrice();
                        // Borrowing requires the full book price upfront, just like buying.
                        // The client price selects a listing tier; the database supplies the amount charged.
                        return price != null && price.signum() >= 0 && price.compareTo(item.unitPrice()) == 0;
                    }).toList();
            if (valid.size() < item.quantity()) throw new IllegalArgumentException("Insufficient stock or changed price for edition " + item.editionId());
            for (int i = 0; i < item.quantity(); i++) {
                BookCopy copy = valid.get(i);
                BigDecimal price = copy.getBuyPrice();
                selected.add(copy); selectedIds.add(copy.getId()); modes.add(item.mode()); prices.add(price);
                subtotal = subtotal.add(price);
            }
        }
        BigDecimal shipping = subtotal.signum() > 0 && subtotal.compareTo(new BigDecimal("50.00")) < 0
                ? new BigDecimal("4.99") : BigDecimal.ZERO;
        BigDecimal tax = subtotal.multiply(new BigDecimal("0.08")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(shipping).add(tax).setScale(2, RoundingMode.UNNECESSARY);
        if (total.compareTo(new BigDecimal("0.50")) < 0 || total.compareTo(new BigDecimal("999999.99")) > 0)
            throw new IllegalArgumentException("Order total must be between AUD 0.50 and 999,999.99");
        Orders order = orders.saveAndFlush(new Orders(buyer, total, Orders.Status.PENDING));
        var lines = new ArrayList<OrderBooks>();
        for (int i = 0; i < selected.size(); i++) {
            var line = new OrderBooks(order, selected.get(i), prices.get(i));
            line.setTransactionMode(modes.get(i));
            if ("borrow".equals(modes.get(i))) line.setBorrowRentPrice(selected.get(i).getRentPrice());
            lines.add(line);
            selected.get(i).setStatus("borrow".equals(modes.get(i)) ? BookCopy.Status.RENTED : BookCopy.Status.SOLD);
        }
        books.saveAll(lines);
        copies.saveAll(selected);
        return paymentRepository.create(order.getId(), key, hash, cents(subtotal), cents(shipping), cents(tax), live, frontendBase);
    }
    private static long cents(BigDecimal amount) { return amount.movePointRight(2).longValueExact(); }
    private static void validate(CheckoutRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty() || request.items().size() > 100)
            throw new IllegalArgumentException("Cart must contain 1–100 lines");
        int count = 0;
        for (var item : request.items()) {
            if (item == null || item.editionId() == null || item.editionId() <= 0 || item.quantity() < 1 || item.quantity() > 100
                    || !("buy".equals(item.mode()) || "borrow".equals(item.mode())) || item.unitPrice() == null
                    || item.unitPrice().signum() < 0 || item.unitPrice().compareTo(new BigDecimal("999999.99")) > 0
                    || item.unitPrice().stripTrailingZeros().scale() > 2)
                throw new IllegalArgumentException("Invalid checkout item");
            count += item.quantity();
        }
        if (count > 100) throw new IllegalArgumentException("A checkout supports at most 100 copies");
    }
    private static String fingerprint(CheckoutRequest request) {
        String value = request.items().stream().map(i -> i.editionId() + ":" + i.isNew() + ":" + i.mode() + ":"
                + i.quantity() + ":" + i.unitPrice().stripTrailingZeros().toPlainString()).sorted().reduce("", (a, b) -> a + "|" + b);
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
