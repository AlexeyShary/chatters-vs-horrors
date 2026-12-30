package io.github.alexsh.chattersvshorrors.characters;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class Csv {
    private Csv() {}

    public record Row(Path file, int line, Map<String,String> fields) {
        public IllegalArgumentException error(String key,String reason) {
            return problem(file,line,key,reason);
        }

        public String required(String key) {
            String value = fields.get(key);
            if (value == null || value.isBlank()) throw error(key,"required value missing");
            return value;
        }

        public BigDecimal number(String key, boolean positive) {
            String value = required(key);
            if (!value.matches("[0-9]+(?:\\.[0-9]+)?")) throw error(key,"expected a non-negative decimal");
            var n = new BigDecimal(value);
            if (positive && n.signum()==0) throw error(key,"expected a positive value");
            return n;
        }

        public long integer(String key, boolean positive) {
            try {
                long n = Long.parseLong(required(key));
                if (n >= (positive ? 1 : 0)) return n;
            } catch (NumberFormatException ignored) {
                // Add CSV location below.
            }
            throw error(key,positive ? "expected a positive integer" : "expected a non-negative integer");
        }
    }

    private static IllegalArgumentException problem(Path file,int line,String field,String message) {
        return new IllegalArgumentException(file+" row "+line+" field "+field+": "+message);
    }

    public static List<Row> read(Path file,String... required) {
        String text;
        try {
            text = Files.readString(file).replaceFirst("^\uFEFF","").replace("\r\n","\n").replace('\r','\n');
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read "+file+": "+e.getMessage(),e);
        }
        List<Row> rows = new ArrayList<>();
        List<String> header = null;
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        int line = 1, start = 1;
        boolean quoted = false, closed = false;
        for (int i=0; i<=text.length(); i++) {
            char c = i==text.length() ? '\n' : text.charAt(i);
            if (quoted) {
                if (c=='"') {
                    if (i+1<text.length() && text.charAt(i+1)=='"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                        closed = true;
                    }
                } else {
                    if (c=='\n') line++;
                    cell.append(c);
                }
            } else if (c==',' || c=='\n') {
                boolean blank = cells.isEmpty() && cell.isEmpty() && !closed;
                cells.add(cell.toString());
                cell.setLength(0);
                closed = false;
                if (c==',') continue;
                if (!blank) {
                    if (header==null) {
                        header = List.copyOf(cells);
                        if (new HashSet<>(header).size()!=header.size() || header.stream().anyMatch(String::isBlank))
                            throw problem(file,start,"header","empty or duplicate column");
                        for (String key : required) if (!header.contains(key))
                            throw problem(file,start,key,"missing column");
                    } else {
                        if (cells.size()!=header.size()) throw problem(file,start,"record","wrong number of fields");
                        Map<String,String> fields = new LinkedHashMap<>();
                        for (int j=0;j<header.size();j++) fields.put(header.get(j),cells.get(j));
                        rows.add(new Row(file,start,Map.copyOf(fields)));
                    }
                }
                cells.clear();
                start = ++line;
            } else if (c=='"' && cell.isEmpty() && !closed) {
                quoted = true;
            } else if (c=='"' || closed) {
                throw problem(file,start,"column "+(cells.size()+1),"invalid quoting");
            } else cell.append(c);
        }
        if (quoted) throw problem(file,start,"column "+(cells.size()+1),"unclosed quote");
        if (rows.isEmpty()) throw problem(file,1,"record","empty catalog");
        return List.copyOf(rows);
    }
}
