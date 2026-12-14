package tv.retwitch.mod;

/** -ea. The default protects offline chat. The explicit channel page choice still wins. */
public final class NativeScreensSelfCheck {
    public static void main(String[] args) {
        assert Toggles.NATIVE_SCREENS.defaultOn;
        for (boolean twitch : new boolean[]{true, false}) {
            assert !UiHider.useRnPage(twitch, 0, true);
            assert UiHider.useRnPage(twitch, 0, false) == twitch;
            for (boolean fix : new boolean[]{true, false}) {
                assert !UiHider.useRnPage(twitch, 1, fix);
                assert UiHider.useRnPage(twitch, 2, fix);
            }
        }
        System.out.println("NativeScreensSelfCheck OK");
    }
}
