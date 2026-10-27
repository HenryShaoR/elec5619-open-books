package elec5619_lab07_group02.bookStore.ticket;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    List<Ticket> findByRequester_IdOrderByUpdatedAtDesc(Long requesterId);
    List<Ticket> findByTypeAndStateOrderByUpdatedAtDesc(Ticket.Type type, Ticket.State state);
    List<Ticket> findByStateNotOrderByUpdatedAtDesc(Ticket.State state);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.id = :id")
    Optional<Ticket> lockById(Long id);
    boolean existsByTypeAndOrderIdAndBookCopyIdAndStateNot(
            Ticket.Type type, Long orderId, Long bookCopyId, Ticket.State state);
}
