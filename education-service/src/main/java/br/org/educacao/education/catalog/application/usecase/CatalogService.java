package br.org.educacao.education.catalog.application.usecase;

import br.org.educacao.education.catalog.application.port.in.PublicCatalogUseCase;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Tag;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CatalogService implements PublicCatalogUseCase {

    private final CatalogStore catalog;
    private final CourseDetailAssembler assembler;

    public CatalogService(CatalogStore catalog, CourseDetailAssembler assembler) {
        this.catalog = catalog;
        this.assembler = assembler;
    }

    @Override
    public PageResult<Course> listPublishedCourses(CatalogFilter filter, int page, int size) {
        return catalog.listPublishedCourses(filter, page, size);
    }

    @Override
    public CourseDetail getPublishedCourse(String slug) {
        Course course = catalog.findCourseBySlug(slug)
                .filter(c -> c.status() == CourseStatus.PUBLISHED)
                .orElseThrow(() -> new NotFoundException("curso não encontrado"));
        return assembler.assemble(course, null);
    }

    @Override
    public List<Category> listCategories() {
        return catalog.listCategories();
    }

    @Override
    public List<Tag> listTags() {
        return catalog.listTags();
    }
}
