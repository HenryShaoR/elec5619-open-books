package elec5619_lab07_group02.bookStore.dto.response;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record PageResponse<T>(
		List<T> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean hasMore
) {
	public PageResponse(List<T> content, int page, int size, long totalElements, int totalPages) {
		this(content, page, size, totalElements, totalPages, page + 1 < totalPages);
	}

	public static <T> PageResponse<T> from(Page<T> page) {
		return new PageResponse<>(
				page.getContent(),
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages(),
				page.hasNext()
		);
	}

	public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
		List<T> mapped = page.getContent().stream().map(mapper).toList();
		return new PageResponse<>(
				mapped,
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages(),
				page.hasNext()
		);
	}
}

