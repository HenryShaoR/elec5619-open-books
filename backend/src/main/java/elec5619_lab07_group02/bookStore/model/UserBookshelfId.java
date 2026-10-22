package elec5619_lab07_group02.bookStore.model;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class UserBookshelfId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "edition_id")
    private Long editionId;

    protected UserBookshelfId() {
        // required by JPA
    }

    public UserBookshelfId(Long userId, Long editionId) {
        this.userId = userId;
        this.editionId = editionId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getEditionId() {
        return editionId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserBookshelfId that)) return false;
        return Objects.equals(userId, that.userId) && Objects.equals(editionId, that.editionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, editionId);
    }
}
