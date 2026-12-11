package br.org.educacao.education.catalog.application.port.in;

import br.org.educacao.education.catalog.application.query.CatalogFilter;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.application.query.PageResult;
import br.org.educacao.education.catalog.domain.model.Category;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.Tag;
import java.util.List;

public interface PublicCatalogUseCase {

    PageResult<Course> listPublishedCourses(CatalogFilter filter, int page, int size);

    CourseDetail getPublishedCourse(String slug);

    List<Category> listCategories();

    List<Tag> listTags();
}
