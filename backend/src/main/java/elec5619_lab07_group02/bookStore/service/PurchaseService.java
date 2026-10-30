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

import java.util.ArrayList;
import elec5619_lab07_group02.bookStore.ai.tool.dto.UnreturnedBookDto;
import elec5619_lab07_group02.bookStore.model.OrderDigitalItem;
import elec5619_lab07_group02.bookStore.repository.OrderDigitalItemRepository;
import elec5619_lab07_group02.bookStore.repository.UserBorrowedBookRepository;

@Service
public class PurchaseService {

    private final OrderBooksRepository orderBooksRepository;
    private final OrdersRepository ordersRepository;
    private final OrderDigitalItemRepository orderDigitalItemRepository;
    private final UserBorrowedBookRepository userBorrowedBookRepository;

    public PurchaseService(
            OrderBooksRepository orderBooksRepository,
            OrdersRepository ordersRepository) {
        this(orderBooksRepository, ordersRepository, null, null);
    }

    public PurchaseService(
            OrderBooksRepository orderBooksRepository,
            OrdersRepository ordersRepository,
            OrderDigitalItemRepository orderDigitalItemRepository) {
        this(orderBooksRepository, ordersRepository, orderDigitalItemRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public PurchaseService(
            OrderBooksRepository orderBooksRepository,
            OrdersRepository ordersRepository,
            OrderDigitalItemRepository orderDigitalItemRepository,
            UserBorrowedBookRepository userBorrowedBookRepository) {
        this.orderBooksRepository = orderBooksRepository;
        this.ordersRepository = ordersRepository;
        this.orderDigitalItemRepository = orderDigitalItemRepository;
        this.userBorrowedBookRepository = userBorrowedBookRepository;
    }

    @Transactional(readOnly = true)
    public List<UnreturnedBookDto> getUnreturnedBooks(Long buyerId) {
        if (buyerId == null || userBorrowedBookRepository == null) {
            return List.of();
        }
        return userBorrowedBookRepository.findUnreturnedBooksByUserId(buyerId);
    }

    @Transactional(readOnly = true)
    public List<elec5619_lab07_group02.bookStore.ai.tool.dto.OrderBookItemDto> getOrderBooksForUser(Long buyerId, Long orderId) {
        if (buyerId == null || orderId == null || ordersRepository == null) {
            return List.of();
        }

        var orderOpt = ordersRepository.findById(orderId);
        if (orderOpt.isEmpty() || !orderOpt.get().getUser().getId().equals(buyerId)) {
            return List.of();
        }

        Orders order = orderOpt.get();
        List<elec5619_lab07_group02.bookStore.ai.tool.dto.OrderBookItemDto> items = new ArrayList<>();

        if (orderBooksRepository != null) {
            for (OrderBooks ob : orderBooksRepository.findByOrder_Id(order.getId())) {
                var edition = ob.getBookCopy().getEdition();
                items.add(new elec5619_lab07_group02.bookStore.ai.tool.dto.OrderBookItemDto(
                        ob.getBookCopy().getId(),
                        edition.getTitle(),
                        edition.getIsbn13() != null ? edition.getIsbn13() : "",
                        edition.getBookType() != null ? edition.getBookType() : "PHYSICAL",
                        ob.getTransactionMode(),
                        ob.getActualPrice(),
                        ob.getReturnTime() != null));
            }
        }

        if (orderDigitalItemRepository != null) {
            for (OrderDigitalItem odi : orderDigitalItemRepository.findByOrderId(order.getId())) {
                var edition = odi.getEdition();
                items.add(new elec5619_lab07_group02.bookStore.ai.tool.dto.OrderBookItemDto(
                        null,
                        edition.getTitle(),
                        edition.getIsbn13() != null ? edition.getIsbn13() : "",
                        odi.getFormat() != null ? odi.getFormat() : edition.getBookType(),
                        "buy",
                        odi.getActualPrice(),
                        false));
            }
        }

        return items;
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
        List<PurchaseHistoryResponse> books = new ArrayList<>();

        if (orderBooksRepository != null) {
            books.addAll(orderBooksRepository.findByOrder_Id(order.getId())
                    .stream()
                    .map(orderBook -> new PurchaseHistoryResponse(
                            orderBook.getBookCopy().getEdition().getTitle(),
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
                            orderBook.getBookCopy().getEdition().getCoverImage(),
                            orderBook.getBookCopy().getEdition().getBookType()
                    ))
                    .toList());
        }

        if (orderDigitalItemRepository != null) {
            books.addAll(orderDigitalItemRepository.findByOrderId(order.getId())
                    .stream()
                    .map(digitalItem -> new PurchaseHistoryResponse(
                            digitalItem.getEdition().getTitle(),
                            digitalItem.getEdition().getIsbn13(),
                            order.getCreatedTime(),
                            digitalItem.getActualPrice(),
                            order.getOrderStatus().name(),
                            "buy",
                            null,
                            null,
                            null,
                            digitalItem.getEdition().getId(),
                            digitalItem.getEdition().getCoverImage(),
                            digitalItem.getFormat() != null ? digitalItem.getFormat() : digitalItem.getEdition().getBookType()
                    ))
                    .toList());
        }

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
