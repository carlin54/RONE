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
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import javax.swing.JFrame;

import jp.sbi.garuda.backend.GarudaBackend;
import jp.sbi.garuda.backend.POJOs.CompatibleGadgetDetails;
import jp.sbi.garuda.backend.exception.NoFileToSendException;
import jp.sbi.garuda.backend.incomingHandler.garudaActionListeners.requests.LoadDataRequestActionListener;
import jp.sbi.garuda.backend.incomingHandler.garudaActionListeners.responses.ActivateGadgetResponseActionListener;
import jp.sbi.garuda.backend.incomingHandler.garudaActionListeners.responses.GetCompatibleGadgetListResponseActionListener;
import jp.sbi.garuda.backend.incomingHandler.responseCodes.GarudaResponseCode;
import jp.sbi.garuda.backend.net.exception.GarudaConnectionNotInitializedException;
import jp.sbi.garuda.backend.net.exception.NetworkConnectionException;
import jp.sbi.garuda.backend.plugin.pipeline.GarudaBackendPipelinePlugin;
import jp.sbi.garuda.backend.ui.GarudaGlassPanel;
import rone.filemanager.ImportSettings;

/**
 * RONE's connection to the Garuda platform (GarudaSDK 2.0).
 *
 * <p>The SDK connects to the Garuda core on {@code localhost:9000} when this object is
 * created, then RONE asks to be activated. After that:
 * <ul>
 * <li>Files other gadgets send to RONE are turned into tables by
 *     {@link IncomingDataImporter} and passed to {@link Listener#dataImported}. The core
 *     is told whether the import worked.</li>
 * <li>{@link #discover(File, String)} asks the core which gadgets accept a file; the
 *     answer arrives at {@link Listener#compatibleGadgetsFound}.</li>
 * </ul>
 *
 * <p>Listener methods are called on SDK threads, not the Swing event thread.
 */
public class GarudaHandler implements AutoCloseable {

	/** What RONE does in response to Garuda events. */
	public interface Listener {
		/** Asked before importing data from a gadget that has no settings in config.txt. */
		boolean confirmImport(IncomingDataImporter.Request request);

		void dataImported(IncomingDataImporter.Result result);

		void importFailed(IncomingDataImporter.Request request, Exception cause);

		void activated();

		void activationFailed(String responseCode);

		void compatibleGadgetsFound(List<CompatibleGadgetDetails> gadgets);

		void discoveryFailed(String message);
	}

	private final GarudaBackend mGarudaBackend;
	private final GarudaBackendPipelinePlugin mPipelinePlugin;
	private final Listener mListener;
	private final Supplier<ImportSettings> mSettings;
	private volatile boolean mActivated;
	private volatile boolean mClosed;

	/**
	 * Connects to the Garuda core and requests activation.
	 *
	 * @param parentFrame the main window, used for the SDK's gadget picker overlay; may be
	 *                    {@code null} (no overlay, for tests)
	 * @param settings    supplies the current import settings each time data arrives
	 * @throws GarudaConnectionNotInitializedException if the Garuda core is not running
	 */
	public GarudaHandler(JFrame parentFrame, Listener listener, Supplier<ImportSettings> settings)
			throws GarudaConnectionNotInitializedException, NetworkConnectionException {
		this.mListener = Objects.requireNonNull(listener, "listener");
		this.mSettings = Objects.requireNonNull(settings, "settings");

		mGarudaBackend = parentFrame == null
				? new GarudaBackend(GarudaConstants.GARUDA_ID, GarudaConstants.GARUDA_NAME)
				: new GarudaBackend(GarudaConstants.GARUDA_ID, GarudaConstants.GARUDA_NAME, parentFrame);
		if (parentFrame != null) {
			mGarudaBackend.addGarudaGlassPanel(parentFrame, null);
		}
		initGarudaListeners();

		mPipelinePlugin = new GarudaBackendPipelinePlugin();
		mGarudaBackend.registerProtocolHandlerPlugin(mPipelinePlugin);

		mGarudaBackend.activateGadget();
	}

	/** True once the core has confirmed activation and the connection has not been closed. */
	public boolean isConnected() {
		return mActivated && !mClosed && mGarudaBackend.isConnectionLive();
	}

	public boolean isActivated() {
		return mActivated;
	}

	public void activateConnection() {
		mGarudaBackend.activateGadget();
	}

	/** The SDK's gadget picker overlay, or {@code null} without a parent frame. */
	public GarudaGlassPanel getGarudaGlassPanel() {
		return mGarudaBackend.getGarudaGlassPanel();
	}

	public GarudaBackendPipelinePlugin getPipelinePlugin() {
		return mPipelinePlugin;
	}

	/**
	 * Asks the core for gadgets that accept {@code file} in {@code fileFormat} (for example
	 * {@code genelist}). The extension is taken from the file name.
	 */
	public void discover(File file, String fileFormat) {
		if (file == null || !file.isFile()) {
			throw new IllegalArgumentException("File does not exist: " + file);
		}
		if (fileFormat == null || fileFormat.trim().isEmpty()) {
			throw new IllegalArgumentException("File format is required");
		}
		mGarudaBackend.getCompatibleGadgetList(file, fileFormat);
	}

	/** Sends the file from the last {@link #discover} call to a gadget. */
	public void sendFileTo(CompatibleGadgetDetails targetGadget, boolean asStream) throws NoFileToSendException {
		if (asStream) {
			mGarudaBackend.sendDataToGadgetAsStream(targetGadget);
		} else {
			mGarudaBackend.sendDataToGadgetAsFile(targetGadget);
		}
	}

	/** Closes the connection to the core. */
	@Override
	public void close() {
		if (!mClosed) {
			mClosed = true;
			mGarudaBackend.stopService();
		}
	}

	/** Handles one incoming file. Package-private so it can be tested without a core. */
	static boolean handleIncomingFile(IncomingDataImporter importer, IncomingDataImporter.Request request, Listener listener) {
		try {
			if (importer.needsConfirmation(request) && !listener.confirmImport(request)) {
				return false;
			}
			IncomingDataImporter.Result result = importer.importData(request);
			listener.dataImported(result);
			return true;
		} catch (IOException | RuntimeException e) {
			listener.importFailed(request, e);
			return false;
		}
	}

	private void initGarudaListeners() {
		mGarudaBackend.getIncomingRequestHandler().addLoadDataRequestActionListener(new LoadDataRequestActionListener() {

			@Override
			public void loadDataRequestReceivedAsFile(File file, String senderId, String senderName,
					String originDeviceId, String currentDeviceId, String fileName, String fileFormat) {
				IncomingDataImporter importer = new IncomingDataImporter(mSettings.get());
				IncomingDataImporter.Request request =
						new IncomingDataImporter.Request(file, senderId, senderName, fileName, fileFormat);
				boolean imported = handleIncomingFile(importer, request, mListener);
				mGarudaBackend.sendLoadDataResponse(senderId, senderName,
						imported ? GarudaResponseCode.RC200 : GarudaResponseCode.RC508,
						originDeviceId, currentDeviceId);
			}

			@Override
			public void loadDataRequestReceivedAsStream(byte[] receivedData, String senderId, String senderName,
					String originDeviceId, String currentDeviceId, String fileName, String fileFormat) {
				// RONE declares no stream inputs in gadget_config.xml, so the core should never
				// send one. Answer "incompatible data type" rather than leave the sender waiting.
				mGarudaBackend.sendLoadDataResponse(senderId, senderName, GarudaResponseCode.RC508,
						originDeviceId, currentDeviceId);
			}
		});

		mGarudaBackend.getIncomingResponseHandler().addActivateGadgetResponseActionListener(new ActivateGadgetResponseActionListener() {
			@Override
			public void gadgetActivationFailed(GarudaResponseCode response) {
				mActivated = false;
				mListener.activationFailed(response == null ? "unknown" : response.id);
			}

			@Override
			public void gadgetActivated() {
				mActivated = true;
				mListener.activated();
			}
		});

		mGarudaBackend.getIncomingResponseHandler().addGetCompatibleGadgetListResponseActionListener(new GetCompatibleGadgetListResponseActionListener() {
			@Override
			public void noCompatibleGadgetsFound(GarudaResponseCode responseCode) {
				mListener.discoveryFailed("No compatible gadgets were found (code " + code(responseCode) + ").");
			}

			@Override
			public void gotErrorOnCompatibleGadgetListRequest(GarudaResponseCode responseCode) {
				mListener.discoveryFailed("Garuda could not list compatible gadgets (code " + code(responseCode) + ").");
			}

			@Override
			public void gotCompatibleGadgetList(List<CompatibleGadgetDetails> gadgetList) {
				mListener.compatibleGadgetsFound(gadgetList);
			}

			@Override
			public void fileNotInOutBoundList(GarudaResponseCode responseCode) {
				mListener.discoveryFailed("This file type is not in RONE's output list in gadget_config.xml (code "
						+ code(responseCode) + ").");
			}
		});
	}

	private static String code(GarudaResponseCode responseCode) {
		return responseCode == null ? "unknown" : responseCode.id;
	}
}
