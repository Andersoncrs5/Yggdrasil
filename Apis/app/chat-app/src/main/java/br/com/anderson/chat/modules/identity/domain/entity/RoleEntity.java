package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Getter
@SuperBuilder
public class RoleEntity extends BaseEntity {

    public static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z][A-Z_]{1,31}$");
    public static final Pattern KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9-]{0,31}$");

    public static final int NAME_MAX_LENGTH = 64;
    public static final int DESCRIPTION_MAX_LENGTH = 256;

    public record Details(
            String name,
            @Nullable String description,
            int displayOrder,
            @Nullable String iconKey,
            @Nullable String colorKey) {

        public Details {
            Objects.requireNonNull(name, "name");
        }
    }

    private String code;
    private String name;
    private @Nullable String description;
    private int displayOrder;
    private boolean active;
    private boolean system;
    private @Nullable String iconKey;
    private @Nullable String colorKey;
    private @Nullable UUID createdBy;

    public static Result<RoleEntity> create(UUID id,
                                            String code,
                                            Details details,
                                            UUID createdBy,
                                            OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(createdBy, "createdBy");
        Objects.requireNonNull(now, "now");

        String normalizedCode = code.strip().toUpperCase(Locale.ROOT);
        Details normalized = normalize(details);

        var errors = new LinkedHashMap<String, List<String>>();
        if (!CODE_PATTERN.matcher(normalizedCode).matches()) {
            errors.put("code", List.of("must have 2 to 32 characters: uppercase letters or underscore, starting with a letter"));
        }
        validate(normalized, errors);

        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        RoleEntity role = RoleEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .code(normalizedCode)
                .name(normalized.name())
                .description(normalized.description())
                .displayOrder(normalized.displayOrder())
                .iconKey(normalized.iconKey())
                .colorKey(normalized.colorKey())
                .active(true)
                .system(false)
                .createdBy(createdBy)
                .build();

        return Result.ok(role);
    }

    public Result<Void> updateDetails(Details details, OffsetDateTime now) {
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(now, "now");

        if (isDeleted()) {
            return Result.notFound("Role not found");
        }

        Details normalized = normalize(details);
        var errors = new LinkedHashMap<String, List<String>>();
        validate(normalized, errors);
        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        if (normalized.equals(currentDetails())) return Result.ok();

        this.name = normalized.name();
        this.description = normalized.description();
        this.displayOrder = normalized.displayOrder();
        this.iconKey = normalized.iconKey();
        this.colorKey = normalized.colorKey();
        touch(now);
        return Result.ok();
    }

    public Result<Void> activate(OffsetDateTime now) {
        if (isDeleted()) {
            return Result.notFound("Role not found");
        }
        if (!active) {
            this.active = true;
            touch(now);
        }
        return Result.ok();
    }

    public Result<Void> deactivate(OffsetDateTime now) {
        if (isDeleted()) {
            return Result.notFound("Role not found");
        }
        if (system) {
            return Result.conflict("System roles cannot be deactivated");
        }
        if (active) {
            this.active = false;
            touch(now);
        }
        return Result.ok();
    }

    public Result<Void> delete(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        if (system) {
            return Result.conflict("System roles cannot be deleted");
        }
        if (!isDeleted()) {
            softDelete(now);
        }
        return Result.ok();
    }

    public Result<Void> restore(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        if (isDeleted()) {
            restoreDeleted(now);
        }
        return Result.ok();
    }

    public boolean isEffective() {
        return active && !isDeleted();
    }

    public boolean isCreatedBySystem() {
        return createdBy == null;
    }

    public Details currentDetails() {
        return new Details(name, description, displayOrder, iconKey, colorKey);
    }

    private static Details normalize(Details details) {
        String iconKey = blankToNull(details.iconKey());
        String colorKey = blankToNull(details.colorKey());
        return new Details(
                details.name().strip(),
                blankToNull(details.description()),
                details.displayOrder(),
                iconKey == null ? null : iconKey.toLowerCase(Locale.ROOT),
                colorKey == null ? null : colorKey.toLowerCase(Locale.ROOT));
    }

    private static void validate(Details details, Map<String, List<String>> errors) {
        if (details.name().isEmpty()) {
            errors.put("name", List.of("is required"));
        } else if (details.name().length() > NAME_MAX_LENGTH) {
            errors.put("name", List.of("exceeds the allowed size"));
        }

        String description = details.description();
        if (description != null && description.length() > DESCRIPTION_MAX_LENGTH) {
            errors.put("description", List.of("exceeds the allowed size"));
        }

        if (details.displayOrder() < 0) {
            errors.put("displayOrder", List.of("must be greater than or equal to 0")); // ck_roles_display_order
        }

        validateKey("iconKey", details.iconKey(), errors);
        validateKey("colorKey", details.colorKey(), errors);
    }

    private static void validateKey(String field, @Nullable String value, Map<String, List<String>> errors) {
        if (value != null && !KEY_PATTERN.matcher(value).matches()) {
            errors.put(field, List.of("must have 1 to 32 characters: lowercase letters, digits or hyphen, starting with a letter"));
        }
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    @Override
    public String toString() {
        return "RoleEntity[id=" + id + ", code=" + code + ", active=" + active
                + ", system=" + system + ", deleted=" + isDeleted() + "]";
    }
}