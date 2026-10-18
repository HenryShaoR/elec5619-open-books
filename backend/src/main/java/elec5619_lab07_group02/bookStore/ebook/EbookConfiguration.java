package elec5619_lab07_group02.bookStore.ebook;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import jakarta.servlet.MultipartConfigElement;

@Configuration
public class EbookConfiguration {
    @Bean
    public MultipartConfigElement ebookMultipartConfig() {
        return new MultipartConfigElement("", 25L * 1024 * 1024, 27L * 1024 * 1024, 0);
    }
}
