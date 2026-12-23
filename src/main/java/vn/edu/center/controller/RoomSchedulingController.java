package vn.edu.center.controller;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.security.Principal;
import vn.edu.center.service.CurrentUserService;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.RoomSchedulingService;
import vn.edu.center.service.RoomSchedulingService.Shift;

@RestController
@RequestMapping("/api/training/room-scheduling")
public class RoomSchedulingController {
    private final RoomSchedulingService scheduling;

    private final CurrentUserService currentUser;

    public RoomSchedulingController(RoomSchedulingService scheduling, CurrentUserService currentUser) {
        this.currentUser = currentUser;
        this.scheduling = scheduling;
    }

    @GetMapping("/room-catalog")
    public List<Map<String,Object>> roomCatalog() { return scheduling.roomCatalog(); }

    @PostMapping("/room-catalog")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> createRoom(@Valid @RequestBody RoomRequest body) {
        return Map.of("id",scheduling.createRoom(body.name(),body.capacity()));
    }

    @DeleteMapping("/room-catalog/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRoom(@PathVariable String id) { scheduling.deleteRoom(id); }

    public record RoomRequest(@NotBlank @Size(max=100) String name,
            @NotNull @jakarta.validation.constraints.Positive Integer capacity) {}

    @GetMapping("/classes")
    public List<Map<String, Object>> classes() {
        return scheduling.classes();
    }

    @GetMapping("/rooms")
    public List<Map<String, Object>> rooms(@RequestParam LocalDate day, @RequestParam Shift shift) {
        return scheduling.rooms(day, shift);
    }

    @GetMapping("/vacant-rooms")
    public List<Map<String,Object>> vacantRooms(@RequestParam LocalDate startDate,@RequestParam LocalDate endDate,
            @RequestParam java.time.LocalTime startTime,@RequestParam java.time.LocalTime endTime,
            @RequestParam java.util.Set<java.time.DayOfWeek> days,@RequestParam int capacity) {
        return scheduling.vacantRooms(startDate,endDate,startTime,endTime,days,capacity);
    }

    @GetMapping("/room-availability")
    public List<RoomSchedulingService.RoomAvailability> roomAvailability(@RequestParam LocalDate startDate,@RequestParam LocalDate endDate,
            @RequestParam java.time.LocalTime startTime,@RequestParam java.time.LocalTime endTime,
            @RequestParam java.util.Set<java.time.DayOfWeek> days,@RequestParam int capacity) {
        return scheduling.roomAvailability(startDate,endDate,startTime,endTime,days,capacity);
    }

    @GetMapping("/sessions")
    public Map<String,Object> sessionOptions(@RequestParam String classId,@RequestParam int total,
            @RequestParam java.util.Set<java.time.DayOfWeek> days,@RequestParam Shift shift) {
        return scheduling.sessionOptions(classId,total,days,shift);
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> scheduleSessions(Principal principal,@Valid @RequestBody BatchSchedule request) {
        var dates = scheduling.scheduleSessions(request.classId(),request.roomId(),request.total(),
                request.days(),request.shift(),currentUser.employeeId(principal));
        return Map.of("dates",dates);
    }

    public record BatchSchedule(@NotBlank @Size(max=36) String classId,@NotBlank @Size(max=36) String roomId,
            @NotNull @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(365) Integer total,
            @NotNull @Size(min=1,max=7) java.util.Set<@NotNull DayOfWeek> days,@NotNull Shift shift) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> schedule(Principal principal, @Valid @RequestBody ScheduleRequest request) {
        return Map.of("id", scheduling.schedule(request.classId(), request.roomId(), request.day(), request.shift(), currentUser.employeeId(principal)));
    }

    public record ScheduleRequest(@NotBlank @Size(max = 36) String classId,
            @NotBlank @Size(max = 36) String roomId, @NotNull LocalDate day, @NotNull Shift shift) {}
}
