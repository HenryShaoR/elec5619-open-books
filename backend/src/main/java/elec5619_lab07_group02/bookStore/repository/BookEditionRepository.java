package elec5619_lab07_group02.bookStore.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.BookEdition;

public interface BookEditionRepository extends JpaRepository<BookEdition, Long> {

	Optional<BookEdition> findByIsbn13(String isbn13);

	boolean existsByIsbn13(String isbn13);
}
