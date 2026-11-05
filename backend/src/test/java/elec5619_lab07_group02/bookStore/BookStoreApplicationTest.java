package elec5619_lab07_group02.bookStore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

class BookStoreApplicationTest {
    @Test
    void entryPointPassesCommandLineArgumentsToSpring() {
        String[] args = {"--server.port=0"};
        try (var spring = mockStatic(SpringApplication.class)) {
            BookStoreApplication.main(args);
            spring.verify(() -> SpringApplication.run(BookStoreApplication.class, args));
        }
        assertThat(new BookStoreApplication()).isNotNull();
    }
}
