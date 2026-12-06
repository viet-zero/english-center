package vn.edu.center.entity;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class CourseImages {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Map<String, String> COVERS = Map.of(
        "tieng anh mat goc & can ban", "01-english-foundation.webp",
        "luyen thi toeic", "02-toeic-intensive.webp",
        "tieng anh giao tiep", "03-communicative-english.webp",
        "tieng anh cong so", "04-business-english.webp",
        "luyen thi ielts", "05-ielts-masterclass.webp",
        "luyen phat am", "06-pronunciation-training.webp",
        "tieng anh tre em", "07-english-kids.webp",
        "luyen thi pte", "08-pte-academic.webp",
        "tieng anh cntt", "09-english-for-it.webp",
        "phong van & viet cv", "10-job-interview-cv.webp"
    );

    private CourseImages() {}

    public static String coverFor(String name) {
        if (name == null) return "/course-cover.jpg";
        String key = MARKS.matcher(Normalizer.normalize(name.strip().toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD)).replaceAll("").replace('đ', 'd');
        String file = COVERS.get(key);
        return file == null ? "/course-cover.jpg" : "/courses/" + file;
    }
}
