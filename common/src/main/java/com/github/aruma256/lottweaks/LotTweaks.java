package com.github.aruma256.lottweaks;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared constants and settings. Loader entry points live in the loader layers. */
public final class LotTweaks {

	public static final String MODID = "lottweaks";
	public static final String NAME = "LotTweaks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

	public static class CONFIG {
		public static int MAX_RANGE = 128;
		public static int REPLACE_INTERVAL = 1;
		public static boolean REQUIRE_OP_TO_USE_REPLACE = false;
		public static boolean DISABLE_ANIMATIONS = false;
		public static boolean SNEAK_TO_SWITCH_GROUP = false;
		public static boolean INVERT_REPLACE_LOCK = false;
		public static boolean SHOW_BLOCKCONFIG_ERROR_LOG_TO_CHAT = true;
	}

	private LotTweaks() {}

}
