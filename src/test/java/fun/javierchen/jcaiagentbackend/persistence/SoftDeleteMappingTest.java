package fun.javierchen.jcaiagentbackend.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import org.hibernate.annotations.SoftDelete;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SoftDeleteMappingTest {

    @Test
    void entitiesWithDeleteIndicatorColumnsUseHibernateSoftDelete() throws Exception {
        List<Class<?>> entities = scanEntities();
        List<String> missingMappings = new ArrayList<>();

        for (Class<?> entity : entities) {
            if (hasDeleteIndicatorColumn(entity) && !hasHibernateSoftDelete(entity)) {
                missingMappings.add(entity.getName());
            }
        }

        assertThat(missingMappings)
                .as("Entities with is_delete/is_deleted columns must use Hibernate soft delete")
                .isEmpty();
    }

    private List<Class<?>> scanEntities() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));

        List<Class<?>> entities = new ArrayList<>();
        for (var beanDefinition : scanner.findCandidateComponents("fun.javierchen.jcaiagentbackend")) {
            entities.add(Class.forName(beanDefinition.getBeanClassName()));
        }
        return entities;
    }

    private boolean hasDeleteIndicatorColumn(Class<?> entity) {
        Class<?> current = entity;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                Column column = field.getAnnotation(Column.class);
                if (column == null) {
                    continue;
                }
                String name = column.name();
                if ("is_delete".equals(name) || "is_deleted".equals(name)) {
                    return true;
                }
            }
            current = current.getSuperclass();
        }
        return false;
    }

    private boolean hasHibernateSoftDelete(Class<?> entity) {
        return entity.isAnnotationPresent(SoftDelete.class);
    }
}
