package br.com.anderson.chat.shared.bases.filter;

import br.com.anderson.chat.shared.bases.filter.enums.DeletedFilterEnum;
import br.com.anderson.chat.shared.page.SortOrder;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class FilterBaseDTO {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;
    public static final int MAX_PAGE = 1000;
    public static final int MAX_SORT_ORDERS = 3;

    private @Nullable UUID id;

    @Min(0)
    private @Nullable Long versionMin;

    @Min(0)
    private @Nullable Long versionMax;

    private @Nullable OffsetDateTime createdAtMin;

    private @Nullable OffsetDateTime createdAtMax;

    private @Nullable OffsetDateTime updatedAtMin;

    private @Nullable OffsetDateTime updatedAtMax;

    private @Nullable OffsetDateTime deletedAtMin;

    private @Nullable OffsetDateTime deletedAtMax;

    @Builder.Default
    private DeletedFilterEnum deleted = DeletedFilterEnum.ACTIVE_ONLY;

    @Min(0)
    @Max(MAX_PAGE)
    @Builder.Default
    private int page = DEFAULT_PAGE;

    @Min(1)
    @Max(MAX_SIZE)
    @Builder.Default
    private int size = DEFAULT_SIZE;

    @Size(max = MAX_SORT_ORDERS)
    @Builder.Default
    private List<@Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9]{0,63}(,(?i:asc|desc))?$") String> sort = List.of();

    public long getOffset() {
        return Math.multiplyExact((long) page, (long) size);
    }

    public List<SortOrder> getSortOrders() {
        return sort.stream().map(SortOrder::parse).toList();
    }

    @AssertTrue(message = "versionMin must be less than or equal to versionMax")
    public boolean isVersionRangeValid() {
        return versionMin == null || versionMax == null || versionMin <= versionMax;
    }

    @AssertTrue(message = "createdAtMin must be before or equal to createdAtMax")
    public boolean isCreatedAtRangeValid() {
        return isValidRange(createdAtMin, createdAtMax);
    }

    @AssertTrue(message = "updatedAtMin must be before or equal to updatedAtMax")
    public boolean isUpdatedAtRangeValid() {
        return isValidRange(updatedAtMin, updatedAtMax);
    }

    @AssertTrue(message = "deletedAtMin must be before or equal to deletedAtMax")
    public boolean isDeletedAtRangeValid() {
        return isValidRange(deletedAtMin, deletedAtMax);
    }

    @AssertTrue(message = "deletedAtMin/deletedAtMax require deleted=DELETED_ONLY or ALL")
    public boolean isDeletedAtFilterConsistent() {
        boolean hasDeletedRange = deletedAtMin != null || deletedAtMax != null;
        return !hasDeletedRange || deleted != DeletedFilterEnum.ACTIVE_ONLY;
    }

    private static boolean isValidRange(@Nullable OffsetDateTime min, @Nullable OffsetDateTime max) {
        return min == null || max == null || !min.isAfter(max);
    }
}