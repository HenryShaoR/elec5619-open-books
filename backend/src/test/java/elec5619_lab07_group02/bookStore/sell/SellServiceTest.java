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

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.service.BookFormatService;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.service.BookAdminService;
import elec5619_lab07_group02.bookStore.service.LoginService;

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
	void rejectsNewBookBeforeLookupOrPublishing() {
		assertThatThrownBy(() -> service.publish(7L,
				new SellCreateRequest("9780441172719", new BigDecimal("19.95"), true)))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("pre-owned");
		verify(bookAdminService, never()).lookupCandidateByIsbn(any());
		verify(listings, never()).saveAndFlush(any(BookCopy.class));
	}

	@Test
	void rejectsEbookIsbnBeforePublishing() {
		when(formats.classifyIsbn("9780441172719")).thenReturn("EBOOK");
		assertThatThrownBy(() -> service.publish(7L,
				new SellCreateRequest("9780441172719", new BigDecimal("19.95"), false)))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("eBook");
		verify(listings, never()).saveAndFlush(any(BookCopy.class));
	}

	@Test
	void rejectsInvalidIsbnBeforeQueryingProvider() {
		assertThatThrownBy(() -> service.lookup(7L, "not-an-isbn"))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("valid ISBN");
		verify(bookAdminService, never()).lookupCandidateByIsbn(any());
	}

	@Test
	void publishesAUserOwnedCopyOfAnExistingEdition() {
		BookEdition edition = edition();
		when(bookAdminService.lookupCandidateByIsbn("9780441172719"))
				.thenReturn(Optional.of(candidate()));
		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.of(edition));
		when(listings.saveAndFlush(any(BookCopy.class))).thenAnswer(invocation -> {
			BookCopy copy = invocation.getArgument(0);
			ReflectionTestUtils.setField(copy, "id", 12L);
			return copy;
		});

		SellListingResponse result = service.publish(7L,
				new SellCreateRequest("978-0441172719", new BigDecimal("19.95"), false));

		assertThat(result.id()).isEqualTo(12L);
		assertThat(result.editionId()).isEqualTo(3L);
		assertThat(result.price()).isEqualByComparingTo("19.95");
		assertThat(result.isNew()).isFalse();
		verify(bookAdminService, never()).add(any(BookRequest.class), any(User.class));
		verify(listings).saveAndFlush(any(BookCopy.class));
	}

	@Test
	void createsMissingEditionFromLookupBeforeListing() {
		BookEdition edition = edition();
		when(bookAdminService.lookupCandidateByIsbn("9780441172719"))
				.thenReturn(Optional.of(candidate()));
		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.empty());
		when(editions.findByIsbn13("9780441172719")).thenReturn(Optional.empty());
		when(bookAdminService.add(any(BookRequest.class), any(User.class))).thenReturn(edition);
		when(listings.saveAndFlush(any(BookCopy.class))).thenAnswer(invocation -> {
			BookCopy copy = invocation.getArgument(0);
			ReflectionTestUtils.setField(copy, "id", 13L);
			return copy;
		});

		SellListingResponse result = service.publish(7L,
				new SellCreateRequest("9780441172719", new BigDecimal("24.00"), false));

		assertThat(result.id()).isEqualTo(13L);
		assertThat(result.isNew()).isFalse();
		verify(bookAdminService).add(any(BookRequest.class), any(User.class));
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

	private static BookEdition edition() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 3L);
		edition.setIsbn13("9780441172719");
		return edition;
	}

	private static BookCandidateDto candidate() {
		return new BookCandidateDto("Dune", List.of("Frank Herbert"),
				"9780441172719", "0441172717", 896, null, null,
				"1965", "Chilton", "OpenLibrary");
	}
}
