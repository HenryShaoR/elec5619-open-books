package elec5619_lab07_group02.bookStore.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import elec5619_lab07_group02.bookStore.model.Payment;

public interface PaymentRepository extends JpaRepository<Payment, String> {
    Optional<Payment> findByStripeChargerId(String stripeChargerId);
}
