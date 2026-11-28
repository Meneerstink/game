import gg.rsmod.game.tools.importer.OsrsNpcImportTool;
import java.util.Arrays;

/** Read-only batch injection into the existing importer; the apply argument is deliberately unreachable. */
class SlayerCachePreflight {
    public static void main(String[] args) {
        if (args.length != 0) throw new IllegalArgumentException("This helper accepts no arguments and cannot apply");
        OsrsNpcImportTool.INSTANCE.getBATCHES().put("slayer99-launch", Arrays.asList(
            6797, 6798, // Nieve and master Steve (not guardian 6799)
            7388, 7389, 7390, 7393, 7394, 7395, 7396, 7397, 7399,
            10397, // Spiked Turoth: pinned Wiki/cache ID; verified by the probe before running this helper
            7401, 7402, 7404, 7405, 7407, 7408, 7411, 7410, 7409
        ));
        OsrsNpcImportTool.main(new String[]{"slayer99-launch"});
    }
}
