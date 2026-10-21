package elec5619_lab07_group02.bookStore.sell;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

/** Public listing IDs for the catalogue and cart; no seller account data is exposed. */
@RestController
@RequestMapping("/api/sell/public")
public class SellCatalogueController {
	private final SellListingRepository listings;

	public SellCatalogueController(SellListingRepository listings) {
		this.listings = listings;
	}

	@GetMapping("/editions/{editionId}/listings")
	@Transactional(readOnly = true)
	public List<SellListingResponse> listings(@PathVariable long editionId) {
		return listings.findAvailableByEditionId(editionId).stream()
				.map(SellListingResponse::from).toList();
	}
}
