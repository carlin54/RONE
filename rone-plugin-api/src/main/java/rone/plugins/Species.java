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
package rone.plugins;

/**
 * The species RONE's search plugins offer, with the name each web service expects.
 * Human, mouse and rat cover RONE's main uses (human data and toxicology in rodents).
 */
public enum Species {
	HUMAN("Human", "Homo sapiens", 9606, "homo_sapiens", "hsapiens", "human"),
	MOUSE("Mouse", "Mus musculus", 10090, "mus_musculus", "mmusculus", "mouse"),
	RAT("Rat", "Rattus norvegicus", 10116, "rattus_norvegicus", "rnorvegicus", "rat");

	private final String mLabel;
	private final String mScientificName;
	private final int mTaxonId;
	private final String mEnsemblName;
	private final String mGProfilerName;
	private final String mNcbiOrganism;

	Species(String label, String scientificName, int taxonId, String ensemblName, String gProfilerName,
			String ncbiOrganism) {
		mLabel = label;
		mScientificName = scientificName;
		mTaxonId = taxonId;
		mEnsemblName = ensemblName;
		mGProfilerName = gProfilerName;
		mNcbiOrganism = ncbiOrganism;
	}

	/** For menus: "Human". */
	public String label() {
		return mLabel;
	}

	/** "Homo sapiens". */
	public String scientificName() {
		return mScientificName;
	}

	/** NCBI Taxonomy ID, used by UniProt and STRING (9606 for human). */
	public int taxonId() {
		return mTaxonId;
	}

	/** Ensembl's species name ("homo_sapiens"). */
	public String ensemblName() {
		return mEnsemblName;
	}

	/** g:Profiler's organism ID ("hsapiens"). */
	public String gProfilerName() {
		return mGProfilerName;
	}

	/** NCBI Entrez organism term ("human"). */
	public String ncbiOrganism() {
		return mNcbiOrganism;
	}
}
