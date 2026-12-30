package com.mojang.blaze3d.preprocessor;

import com.google.common.base.Strings;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.util.FileUtil;
import net.minecraft.util.StringUtil;
import org.jspecify.annotations.Nullable;

public abstract class GlslPreprocessor {
	private static final String C_COMMENT = "/\\*(?:[^*]|\\*+[^*/])*\\*+/";
	private static final String LINE_COMMENT = "//[^\\v]*";

	public List<String> process(final String source) {
		Context context = new Context();
		List<String> sourceList = this.processImports(source, context, "");
		sourceList.set(0, this.setVersion(sourceList.get(0), context.glslVersion));
		return sourceList;
	}

	private static int skipSpaceAndComments(final String s, int i, final int end) {
		while (i < end) {
			char c = s.charAt(i);
			if (Character.isWhitespace(c)) {
				i++;
			} else if (c == '/' && i + 1 < end && s.charAt(i + 1) == '*') {
				int close = s.indexOf("*/", i + 2);
				if (close < 0 || close + 2 > end) {
					return end;
				}
				i = close + 2;
			} else if (c == '/' && i + 1 < end && s.charAt(i + 1) == '/') {
				int nl = s.indexOf('\n', i + 2);
				if (nl < 0 || nl >= end) {
					return end;
				}
				i = nl;
			} else {
				break;
			}
		}
		return i;
	}

	private static boolean onlySpaceBeforeOnLine(final String s, final int pos) {
		int lineStart = s.lastIndexOf('\n', pos - 1) + 1;
		int i = lineStart;
		while (i < pos) {
			char c = s.charAt(i);
			if (Character.isWhitespace(c)) {
				i++;
			} else if (c == '/' && i + 1 < pos && s.charAt(i + 1) == '*') {
				int close = s.indexOf("*/", i + 2);
				if (close < 0 || close + 2 > pos) {
					return false;
				}
				i = close + 2;
			} else {
				return false;
			}
		}
		return true;
	}

	private static boolean isIdentPart(final char c) {
		return Character.isLetterOrDigit(c) || c == '_' || c == '$';
	}

	private static boolean isDirectiveKeyword(final String s, final int pos, final String keyword) {
		if (!s.startsWith(keyword, pos)) {
			return false;
		}
		int after = pos + keyword.length();
		return after >= s.length() || !isIdentPart(s.charAt(after));
	}

	private List<String> processImports(final String source, final Context context, final String parentPath) {
		int thisSourceId = context.sourceId;
		int previousMatchEnd = 0;
		String lineMacro = "";
		List<String> sourceList = Lists.newArrayList();
		int len = source.length();
		int search = 0;

		while (search < len) {
			int hash = source.indexOf('#', search);
			if (hash < 0) {
				break;
			}
			if (!onlySpaceBeforeOnLine(source, hash)) {
				search = hash + 1;
				continue;
			}
			int p = skipSpaceAndComments(source, hash + 1, len);
			if (!isDirectiveKeyword(source, p, "moj_import")) {
				search = hash + 1;
				continue;
			}
			int q = skipSpaceAndComments(source, p + "moj_import".length(), len);
			if (q >= len) {
				break;
			}
			char open = source.charAt(q);
			String path;
			boolean isRelative;
			int directiveEnd;
			if (open == '"') {
				int close = source.indexOf('"', q + 1);
				if (close < 0) {
					search = hash + 1;
					continue;
				}
				path = source.substring(q + 1, close);
				isRelative = true;
				directiveEnd = close + 1;
			} else if (open == '<') {
				int close = source.indexOf('>', q + 1);
				if (close < 0) {
					search = hash + 1;
					continue;
				}
				path = source.substring(q + 1, close);
				isRelative = false;
				directiveEnd = close + 1;
			} else {
				search = hash + 1;
				continue;
			}

			String sourceBeforeImport = source.substring(previousMatchEnd, hash);
			String importPath = parentPath + path;
			String contents = this.applyImport(isRelative, importPath);
			if (!Strings.isNullOrEmpty(contents)) {
				if (!StringUtil.endsWithNewLine(contents)) {
					contents = contents + System.lineSeparator();
				}

				context.sourceId++;
				int importSourceId = context.sourceId;
				List<String> importedSources = this.processImports(contents, context, isRelative ? FileUtil.getFullResourcePath(importPath) : "");
				importedSources.set(
					0, String.format(Locale.ROOT, "#line %d %d\n%s", 0, importSourceId, this.processVersions(importedSources.get(0), context))
				);
				if (!StringUtil.isBlank(sourceBeforeImport)) {
					sourceList.add(sourceBeforeImport);
				}

				sourceList.addAll(importedSources);
			} else {
				String disabledImport = isRelative
					? String.format(Locale.ROOT, "/*#moj_import \"%s\"*/", path)
					: String.format(Locale.ROOT, "/*#moj_import <%s>*/", path);
				sourceList.add(lineMacro + sourceBeforeImport + disabledImport);
			}

			int lineCount = StringUtil.lineCount(source.substring(0, directiveEnd));
			lineMacro = String.format(Locale.ROOT, "#line %d %d", lineCount, thisSourceId);
			previousMatchEnd = directiveEnd;
			search = directiveEnd;
		}

		String remaining = source.substring(previousMatchEnd);
		if (!StringUtil.isBlank(remaining)) {
			sourceList.add(lineMacro + remaining);
		}

		return sourceList;
	}

	private static final class VersionMatch {
		final int start;
		final int end;
		final int digitsStart;
		final int digitsEnd;

		VersionMatch(final int start, final int end, final int digitsStart, final int digitsEnd) {
			this.start = start;
			this.end = end;
			this.digitsStart = digitsStart;
			this.digitsEnd = digitsEnd;
		}
	}

	@Nullable
	private static VersionMatch findVersionDirective(final String source) {
		int len = source.length();
		int search = 0;
		while (search < len) {
			int hash = source.indexOf('#', search);
			if (hash < 0) {
				return null;
			}
			if (!onlySpaceBeforeOnLine(source, hash)) {
				search = hash + 1;
				continue;
			}
			int p = skipSpaceAndComments(source, hash + 1, len);
			if (!isDirectiveKeyword(source, p, "version")) {
				search = hash + 1;
				continue;
			}
			int q = skipSpaceAndComments(source, p + "version".length(), len);
			int digitsStart = q;
			while (q < len && source.charAt(q) >= '0' && source.charAt(q) <= '9') {
				q++;
			}
			if (q == digitsStart) {
				search = hash + 1;
				continue;
			}
			if (q < len && isIdentPart(source.charAt(q))) {
				search = hash + 1;
				continue;
			}
			return new VersionMatch(hash, q, digitsStart, q);
		}
		return null;
	}

	private String processVersions(final String source, final Context context) {
		VersionMatch m = findVersionDirective(source);
		if (m != null) {
			context.glslVersion = Math.max(context.glslVersion, Integer.parseInt(source.substring(m.digitsStart, m.digitsEnd)));
			return source.substring(0, m.start) + "/*" + source.substring(m.start, m.end) + "*/" + source.substring(m.end);
		} else {
			return source;
		}
	}

	private String setVersion(final String source, final int version) {
		VersionMatch m = findVersionDirective(source);
		return m != null
			? source.substring(0, m.digitsStart) + Math.max(version, Integer.parseInt(source.substring(m.digitsStart, m.digitsEnd))) + source.substring(m.digitsEnd)
			: source;
	}

	public abstract @Nullable String applyImport(boolean isRelative, String path);

	public static String injectDefines(final String source, final ShaderDefines defines) {
		if (defines.isEmpty()) {
			return source;
		}
		int versionLineEnd = source.indexOf(10);
		int injectIndex = versionLineEnd + 1;
		return source.substring(0, injectIndex) + defines.asSourceDirectives() + "#line 1 0\n" + source.substring(injectIndex);
	}

	private static final class Context {
		private int glslVersion;
		private int sourceId;
	}
}
