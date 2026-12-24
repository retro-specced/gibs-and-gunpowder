package gibsandgunpowder.test;

/** Lets GIBS_ONLY=SomeClientTest run one client test by itself. */
final class TestFilter {
	private static final String ONLY = System.getenv().getOrDefault("GIBS_ONLY", "");

	private TestFilter() {
	}

	static boolean skips(Object test) {
		return !ONLY.isEmpty() && !ONLY.equals(test.getClass().getSimpleName());
	}
}
