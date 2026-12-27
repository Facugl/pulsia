package com.pulsia.appointment;

import com.pulsia.appointment.AppointmentDtos.*;
import com.pulsia.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class AppointmentService {

    private final DoctorAppointmentRepository repo;

    public AppointmentService(DoctorAppointmentRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> list(Long userId, LocalDate from, LocalDate to) {
        return repo.findByUserIdAndDateBetweenOrderByDateAscTimeAsc(userId, from, to)
                .stream().map(AppointmentResponse::from).toList();
    }

    public AppointmentResponse create(Long userId, AppointmentRequest req) {
        DoctorAppointment a = new DoctorAppointment();
        a.setUserId(userId);
        apply(a, req);
        return AppointmentResponse.from(repo.save(a));
    }

    public AppointmentResponse update(Long userId, Long id, AppointmentRequest req) {
        DoctorAppointment a = get(userId, id);
        apply(a, req);
        return AppointmentResponse.from(a);
    }

    public AppointmentResponse setCompleted(Long userId, Long id, boolean completed) {
        DoctorAppointment a = get(userId, id);
        a.setCompleted(completed);
        return AppointmentResponse.from(a);
    }

    public void delete(Long userId, Long id) {
        repo.delete(get(userId, id));
    }

    private DoctorAppointment get(Long userId, Long id) {
        return repo.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Turno no encontrado"));
    }

    private void apply(DoctorAppointment a, AppointmentRequest req) {
        a.setDate(req.date());
        a.setTime(req.time());
        a.setDoctor(req.doctor().trim());
        a.setSpecialty(blankToNull(req.specialty()));
        a.setLocation(blankToNull(req.location()));
        a.setNotes(blankToNull(req.notes()));
        if (req.completed() != null) a.setCompleted(req.completed());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
