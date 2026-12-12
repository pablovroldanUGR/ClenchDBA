/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package common;

import java.util.Objects;

public class ChristmasObjective {

    public String kind;
    public Pair<Integer, Integer> pos;
    public int id;

    public ChristmasObjective() {
        this.kind = "";
        this.pos = new Pair<>();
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
        return "[CHRISTMAS OBJECTIVE]: " + this.kind + ", " + this.id + ". Position: (" + pos.getFirst() + ", " + pos.getSecond() + ")";
    }
}
