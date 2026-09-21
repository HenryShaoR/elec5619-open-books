package elec5619_lab07_group02.bookStore.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.BookCopy;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {
}
