package elec5619_lab07_group02.bookStore.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.model.OrderBooks;
import elec5619_lab07_group02.bookStore.model.Orders;
import elec5619_lab07_group02.bookStore.repository.OrdersRepository;
import elec5619_lab07_group02.bookStore.repository.OrderBooksRepository;

@Service
public class PurchaseService {

    private final OrderBooksRepository orderBooksRepository;
    private final OrdersRepository ordersRepository;

    public PurchaseService(
            OrderBooksRepository orderBooksRepository,
            OrdersRepository ordersRepository) {
        this.orderBooksRepository = orderBooksRepository;
        this.ordersRepository = ordersRepository;
    }

    public List<OrderBooks> getPurchaseHistory(Long buyerId) {
        return orderBooksRepository.findByOrder_User_IdOrderByOrder_CreatedTimeDesc(buyerId);
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> getPurchaseOrders(Long buyerId) {

        List<Orders> orders =
                ordersRepository.findByUserIdOrderByCreatedTimeDesc(buyerId);

        return orders.stream().map(this::toOrderResponse).toList();
    }

    /** Reusable read-only lookup; callers must authorize access before calling. */
    @Transactional(readOnly = true)
    public Optional<PurchaseOrderResponse> findOrderById(Long orderId) {
        return ordersRepository.findById(orderId).map(this::toOrderResponse);
    }

    private PurchaseOrderResponse toOrderResponse(Orders order) {
        List<PurchaseHistoryResponse> books =
                orderBooksRepository.findByOrder_Id(order.getId())
                        .stream()
                        .map(orderBook -> new PurchaseHistoryResponse(
                                orderBook.getBookCopy().getEdition().getTitle(),
                                orderBook.getBookCopy().getEdition().getIsbn10(),
                                orderBook.getBookCopy().getEdition().getIsbn13(),
                                order.getCreatedTime(),
                                orderBook.getActualPrice(),
                                order.getOrderStatus().name(),
                                orderBook.getTransactionMode(),
                                "borrow".equals(orderBook.getTransactionMode())
                                        ? (orderBook.getBorrowRentPrice() != null
                                            ? orderBook.getBorrowRentPrice() : orderBook.getBookCopy().getRentPrice()) : null,
                                orderBook.getBookCopy().getId(),
                                orderBook.getReturnTime(),
                                orderBook.getBookCopy().getEdition().getId(),
                                orderBook.getBookCopy().getEdition().getCoverImage()
                        ))
                        .toList();

        return new PurchaseOrderResponse(
                order.getId(),
                order.getCreatedTime(),
                order.getTotalAmount(),
                order.getOrderStatus().name(),
                order.isStripeCheckout(),
                books
        );
    }
}
