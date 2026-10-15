package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.Purchase;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    List<Purchase> findByBuyerIdOrderByPurchaseDateDesc(Long buyerId);

    List<Purchase> findByOrderId(Long orderId);
}