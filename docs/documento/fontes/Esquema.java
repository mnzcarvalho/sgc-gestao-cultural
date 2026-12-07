import java.sql.*;
import java.util.*;

/** Lê o esquema do banco do SGC e imprime o dicionário de dados (TSV). */
public class Esquema {
    public static void main(String[] a) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:postgresql://localhost:5432/sgc", "postgres", "postgres")) {
            Map<String, String> chaves = new HashMap<>();
            String sqlC = """
                select tc.table_name, kcu.column_name, tc.constraint_type,
                       ccu.table_name as ref_tabela
                from information_schema.table_constraints tc
                join information_schema.key_column_usage kcu on tc.constraint_name = kcu.constraint_name and tc.table_schema = kcu.table_schema
                left join information_schema.constraint_column_usage ccu on tc.constraint_name = ccu.constraint_name and tc.constraint_type = 'FOREIGN KEY'
                where tc.table_schema = 'public'
                """;
            try (ResultSet r = c.createStatement().executeQuery(sqlC)) {
                while (r.next()) {
                    String k = r.getString(1) + "." + r.getString(2);
                    String t = switch (r.getString(3)) { case "PRIMARY KEY" -> "PK"; case "FOREIGN KEY" -> "FK→" + r.getString(4); case "UNIQUE" -> "UNIQUE"; default -> r.getString(3); };
                    chaves.merge(k, t, (x, y) -> x.contains(y) ? x : x + ", " + y);
                }
            }
            String sql = """
                select table_name, column_name, data_type, character_maximum_length, numeric_precision, numeric_scale,
                       is_nullable, column_default
                from information_schema.columns where table_schema = 'public'
                order by table_name, ordinal_position
                """;
            try (ResultSet r = c.createStatement().executeQuery(sql)) {
                while (r.next()) {
                    String tam = r.getString(4) != null ? r.getString(4)
                            : (r.getString(3).equals("numeric") ? r.getString(5) + "," + r.getString(6) : "-");
                    String k = r.getString(1) + "." + r.getString(2);
                    String rest = chaves.getOrDefault(k, "");
                    if ("NO".equals(r.getString(7))) rest = rest.isEmpty() ? "NOT NULL" : rest + ", NOT NULL";
                    String def = r.getString(8) == null ? "-" : (r.getString(8).startsWith("nextval") ? "auto (identity)" : r.getString(8));
                    System.out.println(String.join("\t", r.getString(1), r.getString(2), r.getString(3), tam, rest.isEmpty() ? "-" : rest, def));
                }
            }
        }
    }
}
