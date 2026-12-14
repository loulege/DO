import com.local.myrili.TextParser;
import com.local.myrili.Calc;
import java.time.*;

public class Dbg {
    public static void main(String[] a) {
        String[] cases = {"今晚7点半健身", "7点半健身", "晚上7点半健身", "今晚", "今晚7点"};
        LocalDate today = LocalDate.of(2026, 12, 12);
        for (String c : cases) {
            TextParser.Draft d = TextParser.parse(c, today, LocalTime.of(10, 0));
            System.out.println(c + " -> title=[" + d.title + "] hasDate=" + d.hasDate
                + " hasTime=" + d.hasTime + " date=" + d.date
                + " start=" + (d.start == null ? "null" : Calc.hm(d.start)));
        }
    }
}
