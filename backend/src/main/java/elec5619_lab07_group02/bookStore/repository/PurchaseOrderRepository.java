package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.PurchaseOrder;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByBuyerIdOrderByOrderDateDesc(Long buyerId);
}
