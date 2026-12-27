package com.pulsia.study;

import com.pulsia.common.NotFoundException;
import com.pulsia.study.StudyDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class StudyService {

    private final MedicalStudyRepository repo;

    public StudyService(MedicalStudyRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<StudyResponse> list(Long userId, LocalDate from, LocalDate to) {
        return repo.findByUserIdAndDateBetweenOrderByDateAscTimeAsc(userId, from, to)
                .stream().map(StudyResponse::from).toList();
    }

    public StudyResponse create(Long userId, StudyRequest req) {
        MedicalStudy s = new MedicalStudy();
        s.setUserId(userId);
        apply(s, req);
        return StudyResponse.from(repo.save(s));
    }

    public StudyResponse update(Long userId, Long id, StudyRequest req) {
        MedicalStudy s = get(userId, id);
        apply(s, req);
        return StudyResponse.from(s);
    }

    public StudyResponse setCompleted(Long userId, Long id, boolean completed) {
        MedicalStudy s = get(userId, id);
        s.setCompleted(completed);
        return StudyResponse.from(s);
    }

    public void delete(Long userId, Long id) {
        repo.delete(get(userId, id));
    }

    private MedicalStudy get(Long userId, Long id) {
        return repo.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Estudio no encontrado"));
    }

    private void apply(MedicalStudy s, StudyRequest req) {
        s.setDate(req.date());
        s.setTime(req.time());
        s.setName(req.name().trim());
        s.setNotes(blankToNull(req.notes()));
        if (req.completed() != null) s.setCompleted(req.completed());
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
