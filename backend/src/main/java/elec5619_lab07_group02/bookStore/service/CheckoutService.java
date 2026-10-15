package elec5619_lab07_group02.bookStore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.dto.response.CheckoutResponse;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.Purchase;
import elec5619_lab07_group02.bookStore.model.PurchaseOrder;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.PurchaseOrderRepository;
import elec5619_lab07_group02.bookStore.repository.PurchaseRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@Service
public class CheckoutService {

    private final BookCopyRepository bookCopyRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseRepository purchaseRepository;
    private final UserRepository userRepository;

    public CheckoutService(
            BookCopyRepository bookCopyRepository,
            PurchaseOrderRepository purchaseOrderRepository,
            PurchaseRepository purchaseRepository,
            UserRepository userRepository) {
        this.bookCopyRepository = bookCopyRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.purchaseRepository = purchaseRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CheckoutResponse checkout(Long buyerId, CheckoutRequest request) {

        if (request == null || request.items() == null
                || request.items().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        User buyer = userRepository.findById(buyerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        if (buyer.getStatus() != User.Status.ACTIVE) {
            throw new IllegalArgumentException("User is not active");
        }

        List<BookCopy> selectedCopies = new ArrayList<>();
        List<String> selectedModes = new ArrayList<>();
        List<BigDecimal> selectedPrices = new ArrayList<>();
        Set<Long> selectedIds = new HashSet<>();

        BigDecimal subtotal = BigDecimal.ZERO;

        // Check all items
        for (CheckoutRequest.CheckoutItem item : request.items()) {

            if (item == null || item.editionId() == null
                    || item.quantity() <= 0) {
                throw new IllegalArgumentException(
                        "Invalid checkout item");
            }

            String mode = item.mode();

            if (!"buy".equals(mode) && !"borrow".equals(mode)) {
                throw new IllegalArgumentException(
                        "Invalid transaction mode");
            }

            if (item.unitPrice() == null
                    || item.unitPrice().compareTo(BigDecimal.ZERO) < 0) {
                 throw new IllegalArgumentException(
                        "Invalid item price");
            }

            List<BookCopy> availableCopies =
                    bookCopyRepository
                            .findByEditionIdAndIsNewAndAvailableTrue(
                                    item.editionId(), item.isNew());

            List<BookCopy> validCopies = availableCopies.stream()
                    .filter(copy -> {
                        BigDecimal price = "buy".equals(mode)
                                ? copy.getBuyPrice()
                                : copy.getRentPrice();

                        return price != null
                                && price.compareTo(item.unitPrice()) == 0;
                    })
                    .filter(copy -> !selectedIds.contains(copy.getId()))
                    .sorted((a, b) ->
                            a.getId().compareTo(b.getId()))
                    .toList();

            if (validCopies.size() < item.quantity()) {
                throw new IllegalArgumentException(
                        "Insufficient stock for edition "
                                + item.editionId());
            }

            for (int i = 0; i < item.quantity(); i++) {
                BookCopy copy = validCopies.get(i);

                BigDecimal price = "buy".equals(mode)
                        ? copy.getBuyPrice()
                        : copy.getRentPrice();

                selectedCopies.add(copy);
                selectedModes.add(mode);
                selectedPrices.add(price);
                selectedIds.add(copy.getId());

                subtotal = subtotal.add(price);
            }
        }

        // Shipping
        BigDecimal shipping =
                subtotal.compareTo(BigDecimal.ZERO) > 0
                && subtotal.compareTo(new BigDecimal("50.00")) < 0
                        ? new BigDecimal("4.99")
                        : BigDecimal.ZERO;

        // Estimated tax
        BigDecimal tax = subtotal
                .multiply(new BigDecimal("0.08"))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalAmount = subtotal
                .add(shipping)
                .add(tax)
                .setScale(2, RoundingMode.HALF_UP);

        // Simulated payment
        PurchaseOrder order = new PurchaseOrder(
                buyer,
                totalAmount,
                PurchaseOrder.Status.PAID
        );

        order = purchaseOrderRepository.save(order);

        List<Purchase> purchases = new ArrayList<>();

        for (int i = 0; i < selectedCopies.size(); i++) {

            BookCopy copy = selectedCopies.get(i);
            String mode = selectedModes.get(i);
            BigDecimal price = selectedPrices.get(i);

            Purchase purchase = new Purchase(
                    buyer,
                    copy,
                    price,
                    Purchase.Status.PAID
            );

            purchase.setOrder(order);
            purchase.setTransactionMode(mode);
            purchases.add(purchase);

            copy.setAvailable(false);

        }

        purchaseRepository.saveAll(purchases);
        bookCopyRepository.saveAll(selectedCopies);

        return new CheckoutResponse(
                order.getId(),
                order.getTotalAmount(),
                order.getOrderStatus().name()
        );
    }
}
