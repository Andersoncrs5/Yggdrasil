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
public class PermissionEntity extends BaseEntity {


    public static final Pattern CODE_PATTERN = Pattern.compile("^[a-z]+(:[a-z_]+){1,2}$");
    public static final Pattern KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9-]{0,31}$");

    public static final int CODE_MAX_LENGTH = 64;
    public static final int NAME_MAX_LENGTH = 64;
    public static final int RESOURCE_MAX_LENGTH = 32;
    public static final int ACTION_MAX_LENGTH = 32;
    public static final int DESCRIPTION_MAX_LENGTH = 256;

    public record Details(
            String name,
            @Nullable String description,
            int displayOrder,
            @Nullable String colorKey) {

        public Details {
            Objects.requireNonNull(name, "name");
        }
    }

    private String code;
    private String name;
    private String resource;
    private String action;
    private @Nullable String colorKey;
    private @Nullable String description;
    private int displayOrder;
    private boolean system;
    private boolean active;
    private @Nullable UUID createdBy;

    public static Result<PermissionEntity> create(UUID id,
                                                  String code,
                                                  Details details,
                                                  UUID createdBy,
                                                  OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(createdBy, "createdBy");
        Objects.requireNonNull(now, "now");

        String normalizedCode = code.strip().toLowerCase(Locale.ROOT);
        Details normalized = normalize(details);

        var errors = new LinkedHashMap<String, List<String>>();
        validateCode(normalizedCode, errors);
        validate(normalized, errors);

        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        int separator = normalizedCode.indexOf(':');

        PermissionEntity permission = PermissionEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .code(normalizedCode)
                .resource(normalizedCode.substring(0, separator))
                .action(normalizedCode.substring(separator + 1))
                .name(normalized.name())
                .description(normalized.description())
                .displayOrder(normalized.displayOrder())
                .colorKey(normalized.colorKey())
                .active(true)
                .system(false)
                .createdBy(createdBy)
                .build();

        return Result.ok(permission);
    }

    public Result<Void> updateDetails(Details details, OffsetDateTime now) {
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(now, "now");

        if (isDeleted()) {
            return Result.notFound("Permission not found");
        }

        Details normalized = normalize(details);
        var errors = new LinkedHashMap<String, List<String>>();
        validate(normalized, errors);
        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        if (normalized.equals(currentDetails())) {
            return Result.ok();
        }

        this.name = normalized.name();
        this.description = normalized.description();
        this.displayOrder = normalized.displayOrder();
        this.colorKey = normalized.colorKey();
        touch(now);
        return Result.ok();
    }

    public Result<Void> activate(OffsetDateTime now) {
        if (isDeleted()) {
            return Result.notFound("Permission not found");
        }
        if (!active) {
            this.active = true;
            touch(now);
        }
        return Result.ok();
    }

    public Result<Void> deactivate(OffsetDateTime now) {
        if (isDeleted()) {
            return Result.notFound("Permission not found");
        }
        if (system) {
            return Result.conflict("System permissions cannot be deactivated");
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
            return Result.conflict("System permissions cannot be deleted");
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

    public String getAuthority() {
        return code;
    }

    public Details currentDetails() {
        return new Details(name, description, displayOrder, colorKey);
    }

    private static void validateCode(String code, Map<String, List<String>> errors) {
        if (code.length() > CODE_MAX_LENGTH || !CODE_PATTERN.matcher(code).matches()) {
            errors.put("code", List.of("must be 'resource:action' or 'resource:sub:action' "
                    + "(lowercase letters; underscore allowed after the resource), up to " + CODE_MAX_LENGTH + " characters"));
            return;
        }

        int separator = code.indexOf(':');
        String resource = code.substring(0, separator);
        String action = code.substring(separator + 1);

        if (resource.length() > RESOURCE_MAX_LENGTH) {
            errors.put("code", List.of("resource part exceeds " + RESOURCE_MAX_LENGTH + " characters"));
        } else if (action.length() > ACTION_MAX_LENGTH) {
            errors.put("code", List.of("action part exceeds " + ACTION_MAX_LENGTH + " characters"));
        }
    }

    private static Details normalize(Details details) {
        String colorKey = blankToNull(details.colorKey());
        return new Details(
                details.name().strip(),
                blankToNull(details.description()),
                details.displayOrder(),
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
            errors.put("displayOrder", List.of("must be greater than or equal to 0")); // ck_permissions_display_order
        }

        String colorKey = details.colorKey();
        if (colorKey != null && !KEY_PATTERN.matcher(colorKey).matches()) {
            errors.put("colorKey", List.of("must have 1 to 32 characters: lowercase letters, digits or hyphen, starting with a letter"));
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
        return "PermissionEntity[id=" + id + ", code=" + code + ", active=" + active
                + ", system=" + system + ", deleted=" + isDeleted() + "]";
    }
}