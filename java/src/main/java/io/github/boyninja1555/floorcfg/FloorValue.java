package io.github.boyninja1555.floorcfg;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public final class FloorValue {
    public enum Type {
        Null,
        String,
        Number,
        Boolean,
        List,
    }

    public final @NotNull Type type;
    private final Object value;

    public @NotNull String StringValue() {
        if (this.type == Type.String && this.value != null) return (String) this.value;
        return "";
    }

    public double NumericalValue() {
        if (this.type == Type.Number && this.value != null) return (double) this.value;
        return 0.0d;
    }

    public boolean BooleanValue() {
        if (this.type == Type.Boolean && this.value != null) return (boolean) this.value;
        return false;
    }

    public List<FloorValue> ListValue() {
        if (this.type == Type.List && this.value != null) return new ArrayList<>((List<FloorValue>) this.value);
        return new ArrayList<>();
    }

    public FloorValue() {
        this.type = Type.Null;
        this.value = null;
    }

    public FloorValue(@NotNull String string) {
        this.type = Type.String;
        this.value = string;
    }

    public FloorValue(double number) {
        this.type = Type.Number;
        this.value = number;
    }

    public FloorValue(boolean booleanValue) {
        this.type = Type.Boolean;
        this.value = booleanValue;
    }

    public FloorValue(List<FloorValue> list) {
        this.type = Type.List;
        this.value = new ArrayList<>(list);
    }
}
