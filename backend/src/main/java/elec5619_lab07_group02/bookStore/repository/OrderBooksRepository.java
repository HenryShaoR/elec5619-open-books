package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.OrderBooks;
import elec5619_lab07_group02.bookStore.model.OrderBooksId;

public interface OrderBooksRepository extends JpaRepository<OrderBooks, OrderBooksId> {

    List<OrderBooks> findByOrder_User_IdOrderByOrder_CreatedTimeDesc(Long userId);

    List<OrderBooks> findByOrder_Id(Long orderId);
}
