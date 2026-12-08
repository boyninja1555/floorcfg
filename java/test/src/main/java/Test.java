import io.github.boyninja1555.floorcfg.FloorConfig;

void main() {
    var config = new FloorConfig();
    config.Load("worked = true", System.err);
    if (config.GetBoolean("worked")) System.out.println("Worked!");
    else System.err.println("Failed!");
}
