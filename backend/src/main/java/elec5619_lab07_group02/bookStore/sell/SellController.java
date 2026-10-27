package elec5619_lab07_group02.bookStore.sell;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/sell")
public class SellController {
	private final SellService sellService;

	public SellController(SellService sellService) {
		this.sellService = sellService;
	}

	@GetMapping("/lookup/{isbn}")
	public BookCandidateDto lookup(@PathVariable String isbn, HttpServletRequest request) {
		return sellService.lookup(requireSellerId(request), isbn);
	}


	@GetMapping("/listings")
	public List<SellListingResponse> mine(HttpServletRequest request) {
		return sellService.mine(requireSellerId(request));
	}

	@DeleteMapping("/listings/{id}")
	public ResponseEntity<Void> withdraw(@PathVariable Long id, HttpServletRequest request) {
		sellService.withdraw(requireSellerId(request), id);
		return ResponseEntity.noContent().build();
	}

	private static Long requireSellerId(HttpServletRequest request) {
		Long sellerId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
		if (sellerId == null) {
			throw LoginException.notSignedIn();
		}
		return sellerId;
	}
}
