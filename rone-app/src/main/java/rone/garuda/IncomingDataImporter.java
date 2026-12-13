/*
 * RONE
 * Copyright (C) [2021] [Carlin. R. Connell]
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package rone.garuda;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import rone.filemanager.DelimitedText;
import rone.filemanager.FileManager;
import rone.filemanager.ImportSettings;
import rone.filemanager.TableData;

/**
 * Decides how to turn a file received from another Garuda gadget into a table.
 *
 * <ol>
 * <li>If {@code config.txt} has settings for the sender (by UUID, then by name), they
 *     give the column names, the separator and whether to skip the first line.</li>
 * <li>Otherwise the file extension decides: {@code .csv} and {@code .tsv} files use their
 *     first row as column names; anything else is read as one value per line, in a
 *     column named after the file format.</li>
 * </ol>
 *
 * <p>This class has no Swing or GarudaSDK dependencies so it can be tested directly.
 */
public final class IncomingDataImporter {

	/** A file sent by another gadget. */
	public static final class Request {
		private final File mFile;
		private final String mSenderId;
		private final String mSenderName;
		private final String mFileName;
		private final String mFileFormat;

		public Request(File file, String senderId, String senderName, String fileName, String fileFormat) {
			this.mFile = Objects.requireNonNull(file, "file");
			this.mSenderId = senderId;
			this.mSenderName = senderName;
			this.mFileName = fileName;
			this.mFileFormat = fileFormat;
		}

		public File file() {
			return mFile;
		}

		public String senderId() {
			return mSenderId;
		}

		public String senderName() {
			return mSenderName;
		}

		public String fileName() {
			return mFileName;
		}

		public String fileFormat() {
			return mFileFormat;
		}

		/** The tab name: {@code "<sender name> (<format>)"}. */
		public String tableName() {
			String sender = isBlank(mSenderName) ? "Garuda" : mSenderName;
			String format = isBlank(mFileFormat) ? extension(mFile.getName()) : mFileFormat;
			return format.isEmpty() ? sender : sender + " (" + format + ")";
		}

		@Override
		public String toString() {
			return "Request[file=" + mFile + ", sender=" + mSenderName + " (" + mSenderId + "), fileName=" + mFileName
					+ ", format=" + mFileFormat + "]";
		}
	}

	/** The table to show. */
	public static final class Result {
		private final String mTableName;
		private final TableData mData;

		public Result(String tableName, TableData data) {
			this.mTableName = tableName;
			this.mData = data;
		}

		public String tableName() {
			return mTableName;
		}

		public TableData data() {
			return mData;
		}
	}

	static boolean isBlank(String value) {
		return value == null || value.trim().isEmpty();
	}

	private final ImportSettings mSettings;

	public IncomingDataImporter(ImportSettings settings) {
		this.mSettings = Objects.requireNonNull(settings, "settings");
	}

	/** The configured settings for this sender, if any. */
	public Optional<ImportSettings.Setting> settingsFor(Request request) {
		return mSettings.findFor(request.senderId(), request.senderName());
	}

	/** True if the user should be asked before importing (no settings for this sender). */
	public boolean needsConfirmation(Request request) {
		return !settingsFor(request).isPresent();
	}

	public Result importData(Request request) throws IOException {
		File file = request.file();
		if (!file.isFile()) {
			throw new IOException("The file sent by " + request.senderName() + " does not exist: " + file);
		}
		Optional<ImportSettings.Setting> setting = settingsFor(request);
		TableData data;
		if (setting.isPresent()) {
			ImportSettings.Setting s = setting.get();
			data = FileManager.loadTable(file, s.separator(), s.columnHeadersArray(), s.skipHeader());
		} else {
			data = importByExtension(request);
		}
		return new Result(request.tableName(), data);
	}

	private static TableData importByExtension(Request request) throws IOException {
		File file = request.file();
		switch (extension(file.getName())) {
			case "csv":
				return DelimitedText.readTable(file.toPath(), DelimitedText.COMMA, true);
			case "tsv":
			case "tab":
				return DelimitedText.readTable(file.toPath(), DelimitedText.TAB, true);
			default:
				String header = firstNonBlank(request.fileFormat(), request.senderName(), "Value");
				return FileManager.loadLines(file, header, false);
		}
	}

	private static String firstNonBlank(String... values) {
		for (String value : values) {
			if (!isBlank(value)) {
				return value;
			}
		}
		return "";
	}

	static String extension(String fileName) {
		int dot = fileName.lastIndexOf('.');
		return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
	}
}
