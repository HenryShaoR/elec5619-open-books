package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.Orders;

public interface OrdersRepository extends JpaRepository<Orders, Long> {

    List<Orders> findByUserIdOrderByCreatedTimeDesc(Long userId);

    List<Orders> findByPaymentId(String paymentId);

    List<Orders> findByStripeChargerId(String stripeChargerId);
}
