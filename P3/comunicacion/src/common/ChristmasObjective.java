package common;

import java.util.Objects;

public class ChristmasObjective {
    public static final String PREFIX = "[CHRISTMAS OBJECTIVE]: ";
    
    public String kind;
    public Pair<Integer, Integer> pos;
    public int id;

    public ChristmasObjective() {
        this.kind = "FIRST";
        this.pos = new Pair<>(-1, -1);
        this.id = 0;
    }

    public ChristmasObjective(String kind, Pair<Integer, Integer> pos, int id) {
        this.kind = kind;
        this.pos = pos;
        this.id = id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        ChristmasObjective that = (ChristmasObjective) o;
        return id == that.id
                && Objects.equals(kind, that.kind)
                && Objects.equals(pos, that.pos);
    }
    
    @Override
    public String toString() {
        return PREFIX + this.kind + " | " + this.id + " | (" + pos.getFirst() + ", " + pos.getSecond() + ")";
    }
    
    public void fromString(String str){
        String sinPrefijo = str.trim().substring(PREFIX.length());
        
        String[] partes = sinPrefijo.split(" \\| ");
        
        this.kind = partes[0];
        this.id = Integer.parseInt(partes[1]);
        
        String coordsStr = partes[2].substring(1, partes[2].length() - 1);
        String[] coords = coordsStr.split(", ");
        
        int x = -1;
        int y = -1;
        if(coords[0] != null)
            x = Integer.parseInt(coords[0]);
        
        if(coords[1] != null )
            y = Integer.parseInt(coords[1]);
        
        this.pos = new Pair<>(x, y);
    }
}
