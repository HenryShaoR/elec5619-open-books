package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.OrderDigitalItem;

public interface OrderDigitalItemRepository extends JpaRepository<OrderDigitalItem, Long> {

    List<OrderDigitalItem> findByOrderId(Long orderId);

    List<OrderDigitalItem> findByOrder_User_Id(Long userId);
}
