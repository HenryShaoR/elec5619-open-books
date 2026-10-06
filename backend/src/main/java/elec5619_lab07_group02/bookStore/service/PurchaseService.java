package elec5619_lab07_group02.bookStore.service;

import java.util.List;

import org.springframework.stereotype.Service;

import elec5619_lab07_group02.bookStore.model.Purchase;
import elec5619_lab07_group02.bookStore.repository.PurchaseRepository;

@Service
public class PurchaseService {

	private final PurchaseRepository purchaseRepository;

	public PurchaseService(PurchaseRepository purchaseRepository) {
		this.purchaseRepository = purchaseRepository;
	}

	public List<Purchase> getPurchaseHistory(Long buyerId) {
		return purchaseRepository.findByBuyerIdOrderByPurchaseDateDesc(buyerId);
	}
}