package elec5619_lab07_group02.bookStore.ai;

import static org.assertj.core.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AiRequestTest {
    @Test
    void optionalSettingsReceiveUsableDefaults() {
        AiRequest request = new AiRequest("system", null, null, null, " ", true);
        assertThat(request.messages()).isEmpty();
        assertThat(request.tools()).isEmpty();
        assertThat(request.temperature()).isEqualTo(0.4);
        assertThat(request.maxOutputTokens()).isEqualTo(512);
        assertThat(request.responseMimeType()).isEqualTo("text/plain");
        assertThat(request.webSearchEnabled()).isTrue();
        assertThat(request.userId()).isNull();
    }

    @Test
    void requestTakesAnImmutableSnapshotOfConversation() {
        var messages = new ArrayList<>(List.of(AiMessage.user("Hello")));
        AiRequest request = new AiRequest("system", messages, 0.2, 64, "text/plain", false);
        messages.clear();
        assertThat(request.messages()).containsExactly(AiMessage.user("Hello"));
        assertThatThrownBy(() -> request.messages().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
