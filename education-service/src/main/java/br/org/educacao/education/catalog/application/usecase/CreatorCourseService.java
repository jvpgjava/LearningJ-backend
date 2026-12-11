package br.org.educacao.education.catalog.application.usecase;

import br.org.educacao.education.catalog.application.port.in.CreatorCourseUseCase;
import br.org.educacao.education.catalog.application.port.out.CatalogStore;
import br.org.educacao.education.catalog.application.query.CourseDetail;
import br.org.educacao.education.catalog.domain.model.BlockKind;
import br.org.educacao.education.catalog.domain.model.ContentSanitizer;
import br.org.educacao.education.catalog.domain.model.Course;
import br.org.educacao.education.catalog.domain.model.CourseLevel;
import br.org.educacao.education.catalog.domain.model.CourseStatus;
import br.org.educacao.education.catalog.domain.model.Lesson;
import br.org.educacao.education.catalog.domain.model.LessonBlock;
import br.org.educacao.education.catalog.domain.model.LessonKind;
import br.org.educacao.education.catalog.domain.model.Module;
import br.org.educacao.education.catalog.domain.service.CourseLifecycle;
import br.org.educacao.education.shared.application.port.out.AuthorizationPort;
import br.org.educacao.education.shared.domain.exception.ConflictException;
import br.org.educacao.education.shared.domain.exception.NotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreatorCourseService implements CreatorCourseUseCase {

    private final CatalogStore catalog;
    private final CourseAccess access;
    private final CourseDetailAssembler assembler;
    private final AuthorizationPort authorization;
    private final ContentSanitizer sanitizer = new ContentSanitizer();

    public CreatorCourseService(CatalogStore catalog, CourseAccess access,
                                CourseDetailAssembler assembler, AuthorizationPort authorization) {
        this.catalog = catalog;
        this.access = access;
        this.assembler = assembler;
        this.authorization = authorization;
    }

    @Override
    @Transactional
    public Course createCourse(UUID actorId, CreateCourseCommand command) {
        authorization.require(actorId, "course:create", "GLOBAL", null);
        if (catalog.slugExists(command.slug())) {
            throw new ConflictException("slug já existe");
        }
        List<UUID> tagIds = resolveTagIds(command.tagSlugs());
        if (command.categorySlug() != null) {
            catalog.findCategoryBySlug(command.categorySlug())
                    .orElseThrow(() -> new NotFoundException("categoria não encontrada"));
        }
        for (UUID prerequisiteId : nullSafe(command.prerequisiteIds())) {
            catalog.findCourseById(prerequisiteId)
                    .orElseThrow(() -> new NotFoundException("pré-requisito não encontrado"));
        }
        Course course = new Course(UUID.randomUUID(), command.slug(), command.title(),
                command.description(), command.level() == null ? CourseLevel.ALL : command.level(),
                command.workloadHours(), command.coverUrl(), actorId, CourseStatus.DRAFT, 1);
        catalog.saveCourse(course);
        catalog.setCourseCategory(course.id(), command.categorySlug());
        catalog.setCourseTags(course.id(), tagIds);
        catalog.setCourseObjectives(course.id(), nullSafe(command.objectives()));
        catalog.setCoursePrerequisites(course.id(), nullSafe(command.prerequisiteIds()));
        return course;
    }

    @Override
    public List<Course> listOwnCourses(UUID actorId) {
        return catalog.listCoursesByOwnerOrCollaborator(actorId);
    }

    @Override
    public CourseDetail getOwnCourse(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireView(actorId, course);
        return assembler.assemble(course, catalog.findScheduledAt(courseId).orElse(null));
    }

    @Override
    @Transactional
    public Course updateCourse(UUID actorId, UUID courseId, UpdateCourseCommand command) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        if (!CourseLifecycle.isEditable(course.status())) {
            throw new ConflictException("curso " + course.status() + " não pode ser editado");
        }
        List<UUID> tagIds = resolveTagIds(command.tagSlugs());
        if (command.categorySlug() != null) {
            catalog.findCategoryBySlug(command.categorySlug())
                    .orElseThrow(() -> new NotFoundException("categoria não encontrada"));
        }
        Course updated = new Course(course.id(), course.slug(), command.title(),
                command.description(), command.level(), command.workloadHours(),
                command.coverUrl(), course.ownerId(), course.status(), course.version() + 1);
        if (!catalog.updateCourse(updated, command.expectedVersion())) {
            throw new ConflictException("versão desatualizada; recarregue o curso");
        }
        catalog.setCourseCategory(courseId, command.categorySlug());
        catalog.setCourseTags(courseId, tagIds);
        catalog.setCourseObjectives(courseId, nullSafe(command.objectives()));
        catalog.setCoursePrerequisites(courseId, nullSafe(command.prerequisiteIds()));
        return updated;
    }

    @Override
    @Transactional
    public Module addModule(UUID actorId, UUID courseId, CreateModuleCommand command) {
        Course course = requireEditable(actorId, courseId);
        int position = command.position() < 0
                ? catalog.nextModulePosition(courseId) : command.position();
        Module module = new Module(UUID.randomUUID(), courseId, command.title(), position, 1);
        catalog.saveModule(module);
        return module;
    }

    @Override
    @Transactional
    public Module updateModule(UUID actorId, UUID courseId, UUID moduleId,
                               UpdateModuleCommand command) {
        requireEditable(actorId, courseId);
        Module module = catalog.findModuleById(moduleId)
                .filter(m -> m.courseId().equals(courseId))
                .orElseThrow(() -> new NotFoundException("módulo não encontrado"));
        Module updated = new Module(module.id(), module.courseId(), command.title(),
                command.position(), module.version() + 1);
        if (!catalog.updateModule(updated, command.expectedVersion())) {
            throw new ConflictException("versão desatualizada; recarregue o módulo");
        }
        return updated;
    }

    @Override
    @Transactional
    public void deleteModule(UUID actorId, UUID courseId, UUID moduleId) {
        requireEditable(actorId, courseId);
        Module module = catalog.findModuleById(moduleId)
                .filter(m -> m.courseId().equals(courseId))
                .orElseThrow(() -> new NotFoundException("módulo não encontrado"));
        catalog.deleteModule(module.id());
    }

    @Override
    @Transactional
    public Lesson addLesson(UUID actorId, UUID courseId, UUID moduleId,
                            CreateLessonCommand command) {
        requireEditable(actorId, courseId);
        Module module = requireModule(courseId, moduleId);
        int position = command.position() < 0
                ? catalog.nextLessonPosition(moduleId) : command.position();
        Lesson lesson = new Lesson(UUID.randomUUID(), module.id(), command.title(), position,
                command.kind() == null ? LessonKind.TEXT : command.kind(), 1);
        catalog.saveLesson(lesson);
        return lesson;
    }

    @Override
    @Transactional
    public Lesson updateLesson(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                               UpdateLessonCommand command) {
        requireEditable(actorId, courseId);
        requireModule(courseId, moduleId);
        Lesson lesson = catalog.findLessonById(lessonId)
                .filter(l -> l.moduleId().equals(moduleId))
                .orElseThrow(() -> new NotFoundException("aula não encontrada"));
        Lesson updated = new Lesson(lesson.id(), lesson.moduleId(), command.title(),
                command.position(), command.kind(), lesson.version() + 1);
        if (!catalog.updateLesson(updated, command.expectedVersion())) {
            throw new ConflictException("versão desatualizada; recarregue a aula");
        }
        return updated;
    }

    @Override
    @Transactional
    public void deleteLesson(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId) {
        requireEditable(actorId, courseId);
        requireModule(courseId, moduleId);
        Lesson lesson = catalog.findLessonById(lessonId)
                .filter(l -> l.moduleId().equals(moduleId))
                .orElseThrow(() -> new NotFoundException("aula não encontrada"));
        catalog.deleteLesson(lesson.id());
    }

    @Override
    @Transactional
    public LessonBlock addBlock(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                                CreateBlockCommand command) {
        requireEditable(actorId, courseId);
        requireModule(courseId, moduleId);
        Lesson lesson = requireLesson(moduleId, lessonId);
        int position = command.position() < 0
                ? catalog.nextBlockPosition(lessonId) : command.position();
        LessonBlock block = LessonBlock.create(UUID.randomUUID(), lesson.id(),
                command.kind() == null ? BlockKind.MARKDOWN : command.kind(),
                command.content(), position, sanitizer);
        catalog.saveBlock(block);
        return block;
    }

    @Override
    @Transactional
    public LessonBlock updateBlock(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                                   UUID blockId, UpdateBlockCommand command) {
        requireEditable(actorId, courseId);
        requireModule(courseId, moduleId);
        requireLesson(moduleId, lessonId);
        LessonBlock block = catalog.findBlockById(blockId)
                .filter(b -> b.lessonId().equals(lessonId))
                .orElseThrow(() -> new NotFoundException("bloco não encontrado"));
        LessonBlock updated = LessonBlock.create(block.id(), block.lessonId(), command.kind(),
                command.content(), command.position(), sanitizer);
        if (!catalog.updateBlock(updated)) {
            throw new NotFoundException("bloco não encontrado");
        }
        return updated;
    }

    @Override
    @Transactional
    public void deleteBlock(UUID actorId, UUID courseId, UUID moduleId, UUID lessonId,
                            UUID blockId) {
        requireEditable(actorId, courseId);
        requireModule(courseId, moduleId);
        requireLesson(moduleId, lessonId);
        LessonBlock block = catalog.findBlockById(blockId)
                .filter(b -> b.lessonId().equals(lessonId))
                .orElseThrow(() -> new NotFoundException("bloco não encontrado"));
        catalog.deleteBlock(block.id());
    }

    private Course requireEditable(UUID actorId, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireEdit(actorId, course);
        if (!CourseLifecycle.isEditable(course.status())) {
            throw new ConflictException("curso " + course.status() + " não pode ser editado");
        }
        return course;
    }

    private Module requireModule(UUID courseId, UUID moduleId) {
        return catalog.findModuleById(moduleId)
                .filter(m -> m.courseId().equals(courseId))
                .orElseThrow(() -> new NotFoundException("módulo não encontrado"));
    }

    private Lesson requireLesson(UUID moduleId, UUID lessonId) {
        return catalog.findLessonById(lessonId)
                .filter(l -> l.moduleId().equals(moduleId))
                .orElseThrow(() -> new NotFoundException("aula não encontrada"));
    }

    private List<UUID> resolveTagIds(List<String> tagSlugs) {
        return nullSafe(tagSlugs).stream()
                .map(slug -> catalog.findTagBySlug(slug)
                        .orElseThrow(() -> new NotFoundException("tag não encontrada: " + slug)))
                .map(t -> t.id())
                .toList();
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
