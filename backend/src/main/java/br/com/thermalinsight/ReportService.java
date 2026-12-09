package br.com.thermalinsight;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

/** RF-06: exportacao do relatorio filtrado em PDF e Excel. */
@Service
class ReportService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DashboardService dash;

    ReportService(DashboardService dash) {
        this.dash = dash;
    }

    private static String fmt(Object iso) {
        if (iso == null) return "";
        String s = String.valueOf(iso).replace(' ', 'T');
        if (s.length() > 19) s = s.substring(0, 19);
        return LocalDateTime.parse(s).format(FMT);
    }

    private static String num(Object o, int dec) {
        return String.format(java.util.Locale.forLanguageTag("pt-BR"), "%." + dec + "f", DashboardService.d(o));
    }

    private String[] headers(boolean money) {
        return money
                ? new String[]{"Início", "Fim", "Data center", "Sala", "Rack", "Servidor", "Duração (min)", "Redução (%)", "Temp. pico (°C)", "kWh extra", "Perda (R$)"}
                : new String[]{"Início", "Fim", "Data center", "Sala", "Rack", "Servidor", "Duração (min)", "Redução (%)", "Temp. pico (°C)", "kWh extra"};
    }

    private String[] row(Map<String, Object> e, boolean money) {
        String[] base = {fmt(e.get("start")), fmt(e.get("end")), (String) e.get("unit"), (String) e.get("room"), (String) e.get("rack"),
                (String) e.get("server"), String.valueOf(e.get("durationMin")), num(e.get("reductionPct"), 1), num(e.get("peakTemp"), 1), num(e.get("extraKwh"), 3)};
        if (!money) return base;
        String[] r = java.util.Arrays.copyOf(base, base.length + 1);
        r[base.length] = num(e.get("lossBrl"), 2);
        return r;
    }

    private String title(Filter f) {
        return "Período: " + f.from().format(FMT) + " a " + f.to().format(FMT)
                + " | Data center: " + (f.unit() == null || f.unit().isBlank() ? "Todos" : f.unit())
                + " | Sala: " + (f.room() == null || f.room().isBlank() ? "Todas" : f.room())
                + (f.server() == null || f.server().isBlank() ? "" : " | Equipamento: " + f.server());
    }

    byte[] excel(Filter f, boolean money) throws Exception {
        Map<String, Object> sum = dash.summary(f, money);
        List<Map<String, Object>> evs = dash.allEvents(f, 20000, money);
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font font = wb.createFont();
            font.setBold(true);
            bold.setFont(font);
            Sheet s1 = wb.createSheet("Resumo");
            String[][] lines = {
                    {"Thermal Insight - Relatório de throttling e perdas", ""},
                    {"Filtros", title(f)},
                    {"Temperatura média (°C)", String.valueOf(sum.get("avgTemp"))},
                    {"Temperatura máxima (°C)", String.valueOf(sum.get("maxTemp"))},
                    {"Eventos de throttling", String.valueOf(sum.get("events"))},
                    {"Minutos em throttling", String.valueOf(sum.get("throttlingMinutes"))},
                    {"kWh extra estimado", String.valueOf(sum.get("extraKwh"))},
                    {"Perda estimada (R$)", money ? String.valueOf(sum.get("lossBrl")) : "sem permissão"},
            };
            for (int i = 0; i < lines.length; i++) {
                Row r = s1.createRow(i);
                r.createCell(0).setCellValue(lines[i][0]);
                r.createCell(1).setCellValue(lines[i][1]);
                if (i == 0) r.getCell(0).setCellStyle(bold);
            }
            s1.setColumnWidth(0, 9000);
            s1.setColumnWidth(1, 14000);
            Sheet s2 = wb.createSheet("Eventos");
            String[] h = headers(money);
            Row hr = s2.createRow(0);
            for (int i = 0; i < h.length; i++) {
                Cell c = hr.createCell(i);
                c.setCellValue(h[i]);
                c.setCellStyle(bold);
                s2.setColumnWidth(i, 4200);
            }
            int n = 1;
            for (Map<String, Object> e : evs) {
                Row r = s2.createRow(n++);
                r.createCell(0).setCellValue(fmt(e.get("start")));
                r.createCell(1).setCellValue(fmt(e.get("end")));
                r.createCell(2).setCellValue((String) e.get("unit"));
                r.createCell(3).setCellValue((String) e.get("room"));
                r.createCell(4).setCellValue((String) e.get("rack"));
                r.createCell(5).setCellValue((String) e.get("server"));
                r.createCell(6).setCellValue(DashboardService.d(e.get("durationMin")));
                r.createCell(7).setCellValue(DashboardService.d(e.get("reductionPct")));
                r.createCell(8).setCellValue(DashboardService.d(e.get("peakTemp")));
                r.createCell(9).setCellValue(DashboardService.d(e.get("extraKwh")));
                if (money) r.createCell(10).setCellValue(DashboardService.d(e.get("lossBrl")));
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    byte[] pdf(Filter f, boolean money) throws Exception {
        Map<String, Object> sum = dash.summary(f, money);
        List<Map<String, Object>> evs = dash.allEvents(f, 400, money);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        PdfWriter.getInstance(doc, out);
        doc.open();
        doc.add(new Paragraph("Thermal Insight - Relatório de throttling e perdas", new Font(Font.HELVETICA, 16, Font.BOLD)));
        doc.add(new Paragraph(title(f), new Font(Font.HELVETICA, 9)));
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Eventos: " + sum.get("events") + "   |   Minutos em throttling: " + sum.get("throttlingMinutes")
                + "   |   kWh extra: " + num(sum.get("extraKwh"), 1)
                + (money ? "   |   Perda estimada: R$ " + num(sum.get("lossBrl"), 2) : "")
                + "   |   Temp. média: " + num(sum.get("avgTemp"), 1) + " °C", new Font(Font.HELVETICA, 10, Font.BOLD)));
        doc.add(new Paragraph(" "));
        String[] h = headers(money);
        PdfPTable t = new PdfPTable(h.length);
        t.setWidthPercentage(100);
        Font hf = new Font(Font.HELVETICA, 8, Font.BOLD);
        Font cf = new Font(Font.HELVETICA, 7);
        for (String x : h) {
            PdfPCell c = new PdfPCell(new Phrase(x, hf));
            c.setBackgroundColor(new java.awt.Color(220, 230, 240));
            t.addCell(c);
        }
        for (Map<String, Object> e : evs) {
            for (String x : row(e, money)) {
                PdfPCell c = new PdfPCell(new Phrase(x, cf));
                c.setHorizontalAlignment(Element.ALIGN_LEFT);
                t.addCell(c);
            }
        }
        doc.add(t);
        if (evs.size() >= 400) doc.add(new Paragraph("Exibindo os 400 eventos mais recentes. Use o Excel para a lista completa.", cf));
        doc.close();
        return out.toByteArray();
    }
}
