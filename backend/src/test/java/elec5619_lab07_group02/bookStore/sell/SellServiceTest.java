package elec5619_lab07_group02.bookStore.sell;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.service.BookFormatService;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.service.BookAdminService;
import elec5619_lab07_group02.bookStore.service.LoginService;
import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.exception.LoginException;

class SellServiceTest {
	private BookAdminService bookAdminService;
	private BookEditionRepository editions;
	private SellListingRepository listings;
	private LoginService loginService;
	private BookFormatService formats;
	private SellService service;
	private User seller;

	@BeforeEach
	void setUp() {
		bookAdminService = mock(BookAdminService.class);
		editions = mock(BookEditionRepository.class);
		listings = mock(SellListingRepository.class);
		loginService = mock(LoginService.class);
		formats = mock(BookFormatService.class);
		service = new SellService(bookAdminService, editions, listings, loginService, formats);
		seller = new User("seller@example.com", "hash", "salt", "Seller");
		ReflectionTestUtils.setField(seller, "id", 7L);
		when(loginService.requireAccount(7L)).thenReturn(seller);
		when(formats.classifyIsbn("9780441172719")).thenReturn("PAPER");
	}

	@Test
	void acquisitionRequiresAnActiveAdminBeforeLookup() {
		assertThatThrownBy(() -> service.acquire(seller, "9780441172719", copyRequest()))
				.isInstanceOf(LoginException.class);
		verify(bookAdminService, never()).lookupCandidateByIsbn(any());
		verify(listings, never()).saveAndFlush(any(BookCopy.class));
	}

	@Test
	void acquisitionRejectsDigitalIsbn() {
		when(formats.classifyIsbn("9780441172719")).thenReturn("AUDIOBOOK");
		assertThatThrownBy(() -> service.acquire(admin(), "9780441172719", copyRequest()))
				.isInstanceOf(SellException.class).hasMessageContaining("audiobooks");
		verify(listings, never()).saveAndFlush(any(BookCopy.class));
	}

	@Test
	void acquisitionReusesEditionAndCreatesOneAdminOwnedCopyAtResalePrices() {
		BookEdition edition = edition();
		User admin = admin();
		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.of(edition));
		when(bookAdminService.lookupCandidateByIsbn("9780441172719")).thenReturn(Optional.of(candidate()));
		when(listings.saveAndFlush(any(BookCopy.class))).thenAnswer(invocation -> {
			BookCopy copy = invocation.getArgument(0);
			assertThat(copy.getEdition()).isSameAs(edition);
			assertThat(copy.getUploadedBy()).isSameAs(admin);
			assertThat(copy.isNew()).isFalse();
			assertThat(copy.getRentPrice()).isEqualByComparingTo("3.50");
			ReflectionTestUtils.setField(copy, "id", 12L);
			return copy;
		});

		var result = service.acquire(admin, "0441172717", copyRequest());

		assertThat(result.editionId()).isEqualTo(3L);
		assertThat(result.price()).isEqualByComparingTo("24.50");
		verify(bookAdminService, never()).add(any(BookRequest.class), any(User.class));
	}

	@Test
	void acquisitionCreatesMissingEditionFromTrustedLookup() {
		User admin = admin();
		when(bookAdminService.lookupCandidateByIsbn("9780441172719")).thenReturn(Optional.of(candidate()));
		when(bookAdminService.add(any(BookRequest.class), any(User.class))).thenAnswer(invocation -> {
			BookRequest request = invocation.getArgument(0);
			assertThat(request.title()).isEqualTo("Dune");
			assertThat(request.isbn13()).isEqualTo("9780441172719");
			assertThat(request.copies()).isEmpty();
			return edition();
		});
		when(listings.saveAndFlush(any(BookCopy.class))).thenAnswer(invocation -> {
			BookCopy copy = invocation.getArgument(0);
			ReflectionTestUtils.setField(copy, "id", 13L);
			return copy;
		});

		assertThat(service.acquire(admin, "9780441172719", copyRequest()).id()).isEqualTo(13L);
		verify(bookAdminService).add(any(BookRequest.class), org.mockito.ArgumentMatchers.eq(admin));
	}

	@Test
	void rejectsInvalidIsbnBeforeQueryingProvider() {
		assertThatThrownBy(() -> service.lookup(7L, "not-an-isbn"))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("valid ISBN");
		verify(bookAdminService, never()).lookupCandidateByIsbn(any());
	}

	@Test
	void cannotWithdrawAnotherSellersCopy() {
		User other = new User("other@example.com", "hash", "salt", "Other");
		ReflectionTestUtils.setField(other, "id", 8L);
		BookCopy copy = new BookCopy(edition(), other, false, new BigDecimal("10.00"), null);
		when(listings.lockById(20L)).thenReturn(Optional.of(copy));

		assertThatThrownBy(() -> service.withdraw(7L, 20L))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("your own listings");
		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
	}

	@Test
	void withdrawMakesOwnCopyUnavailable() {
		BookCopy copy = new BookCopy(edition(), seller, false, new BigDecimal("10.00"), null);
		when(listings.lockById(21L)).thenReturn(Optional.of(copy));

		service.withdraw(7L, 21L);

		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.REMOVED);
	}

	@Test
	void adminCannotSellOrLookupBooks() {
		User admin = admin();
		when(loginService.requireAccount(9L)).thenReturn(admin);

		assertThatThrownBy(() -> service.lookup(9L, "9780441172719"))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("Administrators cannot sell books");
		assertThatThrownBy(() -> service.mine(9L))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("Administrators cannot sell books");
		assertThatThrownBy(() -> service.withdraw(9L, 21L))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("Administrators cannot sell books");
	}

	private static BookEdition edition() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 3L);
		edition.setIsbn13("9780441172719");
		return edition;
	}

	private static User admin() {
		User admin = new User("admin@example.com", "hash", "salt", "Admin");
		ReflectionTestUtils.setField(admin, "id", 9L);
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		return admin;
	}

	private static CopyRequest copyRequest() {
		return new CopyRequest(false, new BigDecimal("24.50"), new BigDecimal("3.50"), 1);
	}

	private static BookCandidateDto candidate() {
		return new BookCandidateDto("Dune", List.of("Frank Herbert"), "9780441172719", 896,
				null, null, "1965", "Chilton", "OpenLibrary");
	}

}
