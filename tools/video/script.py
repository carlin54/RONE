# Narration script. Each beat: (id, text). Sections in order.
SECTIONS = [
 ("intro", "Why RONE", [
  ("i1", "Working with a gene list usually means moving between tools: pasting genes into Reactome, then TargetMine, then a gene ID converter, and reconciling the answers by hand in a spreadsheet."),
  ("i2", "RONE puts all of that in one window. Load your table, select your genes, and search eight online databases: Reactome, TargetMine, InterMine, Ensembl, UniProt, g:Profiler, STRING and NCBI. Every answer comes back as a table."),
  ("i3", "And because everything is a table, you can join any result to your own data, with real SQL joins, without writing a line of code. Then pass the result on to other Garuda gadgets, such as Enrichr or PANTHER."),
  ("i4", "RONE is free and open source. It runs anywhere Java 8 runs, and it is backed by four hundred and sixty automated tests, plus a live check of every database search."),
  ("i5", "In this video, you'll see how to install RONE, how to import and work with tables, how to search each database, how to join tables, and how to pass data to and from other Garuda gadgets. We'll finish with three complete workflows. Chapter markers are in the description."),
 ]),
 ("install", "Install and check", [
  ("s1", "RONE is a gadget for the Garuda platform. You'll need Garuda, where the Community Pack 1.4 is the current release, and Java 8 or newer, which Garuda's installer sets up for you."),
  ("s2", "Download the RONE zip from the GitHub releases page. The file is named after RONE's ID, a long string starting 1 1 1 3 6. Don't rename it: the Gadget Installer uses that name to find the gadget inside."),
  ("s3", "In Garuda, open the Gadget Installer, click Select Files, and choose the zip. Or, close Garuda and unzip it into Garuda's gadgets folder. Start Garuda, and RONE appears on the Dashboard, under Database and Pathways."),
  ("s4", "To check an installation, run the self-test in the gadget folder. It checks the Java version, the Garuda SDK, the settings file, all nine plugins, and every join type, and finishes with: All checks passed."),
  ("s5", "RONE also runs on its own, without Garuda. Run java dash jar on the RONE jar. Everything except sending and receiving data works the same way."),
 ]),
 ("tables", "Import, sort and select", [
  ("t0", "When RONE starts, it shows a short welcome, with a link to the online manual. Tick Don't show this again to skip it. The Help menu brings it back, along with the manual and the About box."),
  ("t1", "Let's load some data. Choose File, Import, from File."),
  ("t2", "This is a small differential expression table: five genes, with log two fold change and p-value. RONE reads comma-separated and tab-delimited text, and uses the first row as the column names."),
  ("t3", "RONE guesses the format from the file extension. Click OK, and the table opens in its own tab."),
  ("t4", "To sort, right-click a column header. Sort by Log 2 F C sorts ascending. Choose the column again to flip to descending. Numbers sort as numbers, not as text."),
  ("t5", "Order by adds tie-breakers, so you can sort by one column, then another. Clear puts the rows back in their original order."),
  ("t6", "Selection drives everything in RONE. Click a cell, drag across cells, or control-click to add more. Click a column header to select the whole column."),
  ("t7", "To keep just part of a table, choose File, Export, to Table, and give it a name. The selection becomes a new table of its own."),
  ("t8", "Export to File writes a CSV with the rows in the order you see them, so a sorted table stays sorted."),
 ]),
 ("plugins", "Search eight databases", [
  ("p1", "Next, searching databases. Select one or more genes, here E G F R, and open the Plugins menu. Each database has its own submenu."),
  ("p2", "Reactome, with Gene Symbols, runs a Reactome pathway analysis for each gene. Searches run in the background, so you can keep working while they finish."),
  ("p3", "A new tab lists every pathway that contains E G F R, across every species Reactome covers. You get the stable pathway ID, whether it's a disease pathway, and Reactome's entities ratio, p-value and F D R."),
  ("p4", "TargetMine is a data warehouse built for drug target discovery. Use with Human Gene Symbols for human data. The all-organisms search also matches the same symbol in other species, such as rat."),
  ("p5", "Each row is a pathway for your gene, with its KEGG class and the gene's Entrez ID, ready to join with anything else."),
  ("p6", "InterMine covers the model organism databases: HumanMine, MouseMine, FlyMine, WormMine, YeastMine, and AllianceMine for rat and zebrafish. Each one has a pathway search and a Gene Ontology search."),
  ("p7", "Enrichment works differently. g:Profiler treats your whole selection as one gene list. Click the Gene header to select every gene, then choose g:Profiler, Functional Enrichment of Selection."),
  ("p8", "Back come the enriched terms from GO, KEGG, Reactome, WikiPathways and more, with adjusted p-values, and a Genes column that shows which of your genes are in each term."),
  ("p9", "STRING returns the ten strongest interaction partners of each gene, with STRING's evidence scores. Here, for T P 53 and E G F R."),
  ("p10", "Ensembl maps symbols to Ensembl gene IDs, with the chromosome, coordinates and strand, for up to a thousand genes per request."),
  ("p11", "UniProt returns the reviewed protein entry, with its function, location and disease notes. And NCBI adds the RefSeq gene summary, and matching GEO data sets."),
  ("p12", "Pick the species in each submenu, and write the symbol the way that species does: T P 53 for human, T r p 53 for mouse. A symbol a database doesn't know simply gives no rows."),
 ]),
 ("join", "Join tables", [
  ("j1", "Every result is a table, and any two tables can be joined. Let's import a pathway annotation table, then open Table, Join Table."),
  ("j2", "Work down the numbered sections. Pick table A, the expression data, and table B, the pathway annotations."),
  ("j3", "Choose the columns you want from each table. Here, all of the expression columns, and the pathway name."),
  ("j4", "Then say which columns must match: Gene equals Gene. You can add more pairs, if rows must match on several columns."),
  ("j5", "Pick a join type. Left inclusive keeps every gene in your data, with pathways where there are any. Inner keeps only the matches, and the exclusive joins show what's missing from one side. There are seven types in all."),
  ("j6", "Name the result and click Join Tables. The join runs in RONE's built-in database, so large tables are fine."),
  ("j7", "E G F R now appears twice, once for each pathway, and T P 53 has a blank, because it isn't in the pathway table. The result is an ordinary table: sort it, export it, search it, or join it again."),
 ]),
 ("garuda", "Share with Garuda gadgets", [
  ("g1", "RONE is a Garuda gadget, so it can pass data to the other gadgets on your computer. Select the gene column, then choose File, Export, to Garuda, as Genelist."),
  ("g2", "Garuda lists the installed gadgets that accept gene lists. Double-click a gadget to send the genes to it and open it, or click outside the panel to close it without sending."),
  ("g3", "Data can also arrive from other gadgets. When a gadget sends RONE a table, RONE asks before importing it, then opens it as a new tab, named after the sender."),
  ("g4", "Some gadgets send tables without a header row. For those, add an import setting to config dot t x t in RONE's folder: the separator, the column names, and whether to skip the first line. Data from that gadget then arrives ready to use, without the question."),
 ]),
 ("workflows", "Three workflows", [
  ("w1", "Here are three ways to put it all together. One: from differential expression to enriched pathways. Import your results, sort by p-value, select the significant genes, and run g:Profiler, or send them to Enrichr or PANTHER."),
  ("w2", "Two: mixed identifiers, one table. Send your genes to Gene ID Converter, receive the converted table, and join it on the symbol, so every row carries every identifier."),
  ("w3", "Three: two databases, side by side. Search the same genes in Reactome and TargetMine, then inner join the two tabs on gene symbol to see where they agree, or use left exclusive to see what only Reactome reports."),
  ("o1", "That's RONE: your gene lists, eight databases, and real joins, in one window, without code. It's free under the G P L. The manual, the source and the download are on GitHub, linked below. If something doesn't work, run the self-test, and open an issue with its output. Thanks for watching."),
 ]),
]

# Spoken-form substitutions applied only for TTS.
SAY = [
 ("g:Profiler", "G Profiler"), ("Garuda", "Garooda"), ("SQL", "sequel"), ("GO,", "G O,"),
 ("KEGG", "Keg"), ("RefSeq", "Ref Seq"), ("GEO", "G E O"), ("Entrez", "On-tray"),
]
