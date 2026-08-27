package elec5619_lab07_group02.bookStore;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// The "test" profile points the datasource at localhost: .env carries the
// container-facing host.docker.internal, which does not resolve on the host
// where `make test` runs.
@SpringBootTest
@ActiveProfiles("test")
class BookStoreApplicationTests {

	@Test
	void contextLoads() {
	}

}
