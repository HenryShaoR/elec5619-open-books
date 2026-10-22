package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;

class BookCopyServiceTest {

	private BookCopyRepository copies;
	private BookCopyService service;

	@BeforeEach
	void setUp() {
		copies = mock(BookCopyRepository.class);
		service = new BookCopyService(copies);
	}

	@Test
	void listCopiesReturnsMappedAdminCopies() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 10L);
		edition.setIsbn13("9780441172719");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		BookCopy copy = new BookCopy(edition, admin, true, new BigDecimal("25.00"), new BigDecimal("5.00"));
		ReflectionTestUtils.setField(copy, "id", 100L);

		when(copies.findAllWithDetails(any(Sort.class))).thenReturn(List.of(copy));

		List<AdminCopyResponse> result = service.listCopies();

		assertThat(result).hasSize(1);
		AdminCopyResponse resp = result.get(0);
		assertThat(resp.id()).isEqualTo(100L);
		assertThat(resp.editionId()).isEqualTo(10L);
		assertThat(resp.title()).isEqualTo("Dune");
		assertThat(resp.isbn13()).isEqualTo("9780441172719");
		assertThat(resp.isNew()).isTrue();
		assertThat(resp.buyPrice()).isEqualByComparingTo("25.00");
		assertThat(resp.rentPrice()).isEqualByComparingTo("5.00");
		assertThat(resp.uploadedByEmail()).isEqualTo("admin@bookstore.com");
	}

	@Test
	void listCopiesForEditionReturnsPagedAdminCopies() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 10L);
		edition.setIsbn13("9780441172719");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		BookCopy copy = new BookCopy(edition, admin, true, new BigDecimal("25.00"), new BigDecimal("5.00"));
		ReflectionTestUtils.setField(copy, "id", 100L);

		when(copies.findByEditionIdWithDetails(eq(10L), eq(100L), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(copy)));

		Page<AdminCopyResponse> result = service.listCopiesForEdition(10L, 100L, Pageable.unpaged());

		assertThat(result.getContent()).hasSize(1);
		AdminCopyResponse resp = result.getContent().get(0);
		assertThat(resp.id()).isEqualTo(100L);
		assertThat(resp.editionId()).isEqualTo(10L);
	}

	@Test
	void updateCopiesUpdatesMatchingAvailableCopies() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, false, new BigDecimal("15.00"), null);
		ReflectionTestUtils.setField(copy, "id", 100L);

		when(copies.findByIdInAndEditionId(List.of(100L), 10L)).thenReturn(List.of(copy));

		UpdateCopiesRequest req = new UpdateCopiesRequest(List.of(100L), true, new BigDecimal("25.00"), new BigDecimal("6.00"), true);
		service.updateCopies(10L, req);

		assertThat(copy.isNew()).isTrue();
		assertThat(copy.getBuyPrice()).isEqualByComparingTo("25.00");
		assertThat(copy.getRentPrice()).isEqualByComparingTo("6.00");
		verify(copies).saveAll(List.of(copy));
	}

	@Test
	void updateCopiesThrowsWhenCopyIsSold() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, false, new BigDecimal("15.00"), null);
		ReflectionTestUtils.setField(copy, "id", 100L);
		copy.setStatus(BookCopy.Status.SOLD);

		when(copies.findByIdInAndEditionId(List.of(100L), 10L)).thenReturn(List.of(copy));

		UpdateCopiesRequest req = new UpdateCopiesRequest(List.of(100L), true, new BigDecimal("25.00"), null, null);
		assertThatThrownBy(() -> service.updateCopies(10L, req))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("sold");
	}

	@Test
	void updateCopiesAllowsTogglingBetweenAvailableAndRemoved() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, false, new BigDecimal("15.00"), null);
		ReflectionTestUtils.setField(copy, "id", 100L);
		copy.setStatus(BookCopy.Status.AVAILABLE);

		when(copies.findByIdInAndEditionId(List.of(100L), 10L)).thenReturn(List.of(copy));

		// Toggle to REMOVED
		UpdateCopiesRequest removeReq = new UpdateCopiesRequest(List.of(100L), null, null, null, null, "REMOVED");
		service.updateCopies(10L, removeReq);
		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.REMOVED);

		// Toggle back to AVAILABLE
		UpdateCopiesRequest availReq = new UpdateCopiesRequest(List.of(100L), null, null, null, null, "AVAILABLE");
		service.updateCopies(10L, availReq);
		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
	}

	@Test
	void batchDeleteCopiesDeletesAvailableCopies() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, false, new BigDecimal("15.00"), null);
		ReflectionTestUtils.setField(copy, "id", 100L);

		when(copies.findByIdInAndEditionId(List.of(100L), 10L)).thenReturn(List.of(copy));

		service.batchDeleteCopies(10L, List.of(100L));

		verify(copies).deleteAll(List.of(copy));
	}

	@Test
	void batchDeleteCopiesThrowsWhenCopyIsSold() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, false, new BigDecimal("15.00"), null);
		ReflectionTestUtils.setField(copy, "id", 100L);
		copy.setStatus(BookCopy.Status.SOLD);

		when(copies.findByIdInAndEditionId(List.of(100L), 10L)).thenReturn(List.of(copy));

		assertThatThrownBy(() -> service.batchDeleteCopies(10L, List.of(100L)))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("sold");
	}

	@Test
	void removeCopyDeletesExistingCopy() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, true, new BigDecimal("25.00"), null);
		when(copies.findById(100L)).thenReturn(Optional.of(copy));

		service.removeCopy(100L);

		verify(copies).delete(copy);
	}

	@Test
	void removeCopyThrowsNotFoundWhenCopyDoesNotExist() {
		when(copies.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.removeCopy(999L))
				.isInstanceOf(BookAdminException.class)
				.extracting(e -> ((BookAdminException) e).getStatus())
				.isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void createCopiesAddsCopiesToEdition() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@test.com", "hash", "salt", "admin");
		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 2);

		service.createCopies(edition, admin, List.of(copyReq));

		assertThat(edition.getCopies()).hasSize(2);
		for (BookCopy copy : edition.getCopies()) {
			assertThat(copy.getEdition()).isSameAs(edition);
			assertThat(copy.getUploadedBy()).isSameAs(admin);
			assertThat(copy.isNew()).isTrue();
			assertThat(copy.getBuyPrice()).isEqualByComparingTo("20.00");
			assertThat(copy.getRentPrice()).isEqualByComparingTo("5.00");
		}
	}

	@Test
	void createCopiesThrowsWhenUploaderIsNull() {
		BookEdition edition = new BookEdition("Dune");
		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 1);

		assertThatThrownBy(() -> service.createCopies(edition, null, List.of(copyReq)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void createCopiesDoesNothingWhenRequestsNullOrEmpty() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@test.com", "hash", "salt", "admin");

		service.createCopies(edition, admin, null);
		assertThat(edition.getCopies()).isEmpty();

		service.createCopies(edition, admin, List.of());
		assertThat(edition.getCopies()).isEmpty();
	}
}
