package elec5619_lab07_group02.bookStore.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.model.Purchase;
import elec5619_lab07_group02.bookStore.model.PurchaseOrder;
import elec5619_lab07_group02.bookStore.repository.PurchaseOrderRepository;
import elec5619_lab07_group02.bookStore.repository.PurchaseRepository;

@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;

    public PurchaseService(
            PurchaseRepository purchaseRepository,
            PurchaseOrderRepository purchaseOrderRepository) {
        this.purchaseRepository = purchaseRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
    }

    public List<Purchase> getPurchaseHistory(Long buyerId) {
        return purchaseRepository.findByBuyerIdOrderByPurchaseDateDesc(buyerId);
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> getPurchaseOrders(Long buyerId) {

        List<PurchaseOrder> orders =
                purchaseOrderRepository.findByBuyerIdOrderByOrderDateDesc(buyerId);

        return orders.stream().map(order -> {

            List<PurchaseHistoryResponse> books =
                    purchaseRepository.findByOrderId(order.getId())
                            .stream()
                            .map(purchase -> new PurchaseHistoryResponse(
                                    purchase.getBookCopy().getEdition().getTitle(),
                                    purchase.getBookCopy().getEdition().getIsbn10(),
                                    purchase.getBookCopy().getEdition().getIsbn13(),
                                    purchase.getPurchaseDate(),
                                    purchase.getPaymentAmount(),
                                    purchase.getOrderStatus().name(),
                                    purchase.getTransactionMode()
                            ))
                            .toList();

            return new PurchaseOrderResponse(
                    order.getId(),
                    order.getOrderDate(),
                    order.getTotalAmount(),
                    order.getOrderStatus().name(),
                    books
            );

        }).toList();
    }
}
