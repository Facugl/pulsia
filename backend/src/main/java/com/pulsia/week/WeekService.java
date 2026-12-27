package com.pulsia.week;

import com.pulsia.appointment.AppointmentDtos.AppointmentResponse;
import com.pulsia.appointment.AppointmentService;
import com.pulsia.diet.DietDtos.DietEntryResponse;
import com.pulsia.diet.DietService;
import com.pulsia.medication.MedicationDtos.DoseResponse;
import com.pulsia.medication.MedicationService;
import com.pulsia.study.StudyDtos.StudyResponse;
import com.pulsia.study.StudyService;
import com.pulsia.user.UserRepository;
import com.pulsia.vitals.VitalsDtos.LatestVitals;
import com.pulsia.vitals.VitalsService;
import com.pulsia.week.WeekDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class WeekService {

    private final DietService diet;
    private final StudyService studies;
    private final AppointmentService appointments;
    private final MedicationService medications;
    private final UserRepository users;
    private final VitalsService vitals;
    private final Clock clock;

    public WeekService(DietService diet, StudyService studies, AppointmentService appointments,
                       MedicationService medications, UserRepository users, VitalsService vitals,
                       Clock clock) {
        this.diet = diet;
        this.studies = studies;
        this.appointments = appointments;
        this.medications = medications;
        this.users = users;
        this.vitals = vitals;
        this.clock = clock;
    }

    public static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public WeekView week(Long userId, LocalDate anyDayOfWeek) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = mondayOf(anyDayOfWeek != null ? anyDayOfWeek : today);
        LocalDate end = start.plusDays(6);

        Map<LocalDate, List<DietEntryResponse>> dietByDay = group(diet.list(userId, start, end), DietEntryResponse::date);
        Map<LocalDate, List<StudyResponse>> studiesByDay = group(studies.list(userId, start, end), StudyResponse::date);
        Map<LocalDate, List<AppointmentResponse>> apptByDay = group(appointments.list(userId, start, end), AppointmentResponse::date);
        Map<LocalDate, List<DoseResponse>> doses = medications.doses(userId, start, end);

        List<DayView> days = new ArrayList<>(7);
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            days.add(new DayView(d, d.getDayOfWeek(), d.equals(today),
                    dietByDay.getOrDefault(d, List.of()),
                    studiesByDay.getOrDefault(d, List.of()),
                    apptByDay.getOrDefault(d, List.of()),
                    doses.getOrDefault(d, List.of())));
        }
        return new WeekView(start, end, today, days);
    }

    public DashboardView dashboard(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        WeekView week = week(userId, today);
        DayView todayView = week.days().stream().filter(DayView::today).findFirst().orElseThrow();

        List<AppointmentResponse> upcoming = week.days().stream()
                .flatMap(d -> d.appointments().stream())
                .filter(a -> !a.completed() && !LocalDateTime.of(a.date(), a.time()).isBefore(now))
                .toList();
        List<StudyResponse> pending = week.days().stream()
                .flatMap(d -> d.studies().stream())
                .filter(s -> !s.completed() && !s.date().isBefore(today))
                .toList();
        int taken = (int) todayView.medications().stream().filter(DoseResponse::taken).count();
        boolean linked = users.findById(userId).map(u -> u.getTelegramChatId() != null).orElse(false);

        LatestVitals latest = vitals.latest(userId);

        return new DashboardView(today, week.weekStart(), week.weekEnd(), todayView, upcoming, pending,
                taken, todayView.medications().size(), linked, latest.bloodPressure(), latest.glucose());
    }

    private static <T> Map<LocalDate, List<T>> group(List<T> items, Function<T, LocalDate> dateFn) {
        return items.stream().collect(Collectors.groupingBy(dateFn));
    }
}
