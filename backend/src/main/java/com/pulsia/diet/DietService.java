package com.pulsia.diet;

import com.pulsia.common.BadRequestException;
import com.pulsia.common.NotFoundException;
import com.pulsia.week.WeekService;
import com.pulsia.diet.DietDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class DietService {

    private final DietEntryRepository repo;

    public DietService(DietEntryRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<DietEntryResponse> list(Long userId, LocalDate from, LocalDate to) {
        // meal_type se guarda como texto: la base lo ordenaría alfabéticamente (BREAKFAST, DINNER, LUNCH...).
        // Se ordena acá por el orden del día, que es el del enum.
        return repo.findByUserIdAndDateBetweenOrderByDateAscMealTypeAscIdAsc(userId, from, to).stream()
                .sorted(Comparator.comparing(DietEntry::getDate)
                        .thenComparing(e -> e.getMealType().ordinal())
                        .thenComparing(DietEntry::getId))
                .map(DietEntryResponse::from).toList();
    }

    public DietEntryResponse create(Long userId, DietEntryRequest req) {
        DietEntry e = new DietEntry();
        e.setUserId(userId);
        apply(e, req);
        return DietEntryResponse.from(repo.save(e));
    }

    public DietEntryResponse update(Long userId, Long id, DietEntryRequest req) {
        DietEntry e = get(userId, id);
        apply(e, req);
        return DietEntryResponse.from(e);
    }

    public DietEntryResponse setCompleted(Long userId, Long id, boolean completed) {
        DietEntry e = get(userId, id);
        e.setCompleted(completed);
        return DietEntryResponse.from(e);
    }

    public void delete(Long userId, Long id) {
        repo.delete(get(userId, id));
    }

    /**
     * Copia el plan de comidas de una semana a otra (lunes→lunes, martes→martes...), sin marcar como cumplidas.
     * Las comidas que ya existen igual en la semana destino no se duplican.
     */
    public CopyWeekResponse copyWeek(Long userId, LocalDate fromAnyDay, LocalDate toAnyDay) {
        LocalDate fromStart = WeekService.mondayOf(fromAnyDay);
        LocalDate toStart = WeekService.mondayOf(toAnyDay);
        if (fromStart.equals(toStart)) throw new BadRequestException("Elegí una semana distinta a la de origen");
        long shift = ChronoUnit.DAYS.between(fromStart, toStart);

        Set<String> existing = new HashSet<>();
        for (DietEntry e : repo.findByUserIdAndDateBetweenOrderByDateAscMealTypeAscIdAsc(userId, toStart, toStart.plusDays(6))) {
            existing.add(key(e.getDate(), e.getMealType(), e.getDescription()));
        }
        int copied = 0, skipped = 0;
        for (DietEntry src : repo.findByUserIdAndDateBetweenOrderByDateAscMealTypeAscIdAsc(userId, fromStart, fromStart.plusDays(6))) {
            LocalDate date = src.getDate().plusDays(shift);
            if (!existing.add(key(date, src.getMealType(), src.getDescription()))) {
                skipped++;
                continue;
            }
            DietEntry e = new DietEntry();
            e.setUserId(userId);
            e.setDate(date);
            e.setMealType(src.getMealType());
            e.setDescription(src.getDescription());
            repo.save(e);
            copied++;
        }
        return new CopyWeekResponse(copied, skipped);
    }

    private static String key(LocalDate d, MealType m, String description) {
        return d + "|" + m + "|" + description.trim().toLowerCase();
    }

    private DietEntry get(Long userId, Long id) {
        return repo.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Comida no encontrada"));
    }

    private void apply(DietEntry e, DietEntryRequest req) {
        e.setDate(req.date());
        e.setMealType(req.mealType());
        e.setDescription(req.description().trim());
        if (req.completed() != null) e.setCompleted(req.completed());
    }
}
