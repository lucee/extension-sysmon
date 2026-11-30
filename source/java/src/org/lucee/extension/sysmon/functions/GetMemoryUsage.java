package org.lucee.extension.sysmon.functions;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;

import lucee.loader.engine.CFMLEngine;
import lucee.loader.engine.CFMLEngineFactory;
import lucee.runtime.PageContext;
import lucee.runtime.exp.FunctionException;
import lucee.runtime.exp.PageException;
import lucee.runtime.type.Query;
import lucee.runtime.type.Struct;
import oshi.SystemInfo;
import oshi.hardware.GlobalMemory;

/**
 * No-arg: OS memory struct (this extension). With type heap/non_heap: JVM
 * memory-pool query, matching core GetMemoryUsage so we do not break
 * lucee/test/run-tests.cfm.
 */
public class GetMemoryUsage extends FunctionSupport {

	private static final long serialVersionUID = 1L;

	@Override
	public Object invoke(PageContext pc, Object[] args) throws PageException {
		String type = null;
		if (args != null && args.length > 0 && args[0] != null) {
			type = args[0].toString();
		}
		return call(pc, type);
	}

	public static Object call(PageContext pc) throws PageException {
		return call(pc, null);
	}

	public static Object call(PageContext pc, String type) throws PageException {
		if (type == null || type.trim().isEmpty()) {
			return osMemory();
		}
		String t = type.trim().toLowerCase();
		MemoryType filter;
		if ("heap".equals(t)) {
			filter = MemoryType.HEAP;
		}
		else if ("non_heap".equals(t) || "nonheap".equals(t) || "non-heap".equals(t) || "none_heap".equals(t)
				|| "noneheap".equals(t) || "none-heap".equals(t)) {
			filter = MemoryType.NON_HEAP;
		}
		else {
			throw new FunctionException(pc, "GetMemoryUsage", 1, "type",
					"invalid value [" + type + "], valid values are [heap,non_heap]");
		}
		return jvmMemory(filter);
	}

	private static Struct osMemory() {
		CFMLEngine engine = CFMLEngineFactory.getInstance();
		GlobalMemory mem = new SystemInfo().getHardware().getMemory();
		long total = mem.getTotal();
		long available = mem.getAvailable();
		long used = total - available;
		double percent = total == 0 ? 0 : (used * 100.0) / total;
		Struct sct = engine.getCreationUtil().createStruct();
		sct.setEL("total", Double.valueOf(total));
		sct.setEL("used", Double.valueOf(used));
		sct.setEL("available", Double.valueOf(available));
		sct.setEL("percent", Double.valueOf(percent));
		return sct;
	}

	private static Query jvmMemory(MemoryType filter) throws PageException {
		CFMLEngine engine = CFMLEngineFactory.getInstance();
		Query qry = engine.getCreationUtil().createQuery(new String[] { "name", "type", "used", "max", "init" }, 0,
				"memory");
		int row = 0;
		for (MemoryPoolMXBean bean: ManagementFactory.getMemoryPoolMXBeans()) {
			if (bean.getType() != filter) continue;
			MemoryUsage usage = bean.getUsage();
			row++;
			qry.addRow();
			qry.setAt("name", row, bean.getName());
			qry.setAt("type", row, bean.getType().name());
			qry.setAt("max", row, Double.valueOf(usage.getMax()));
			qry.setAt("used", row, Double.valueOf(usage.getUsed()));
			qry.setAt("init", row, Double.valueOf(usage.getInit()));
		}
		return qry;
	}
}
