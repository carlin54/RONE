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
package rone.ui;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JList;
import javax.swing.JLabel;
import javax.swing.DefaultListModel;
import javax.swing.JComboBox;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;

import rone.filemanager.Database;
import rone.filemanager.Database.Join;
import rone.ui.DatabaseTabbedPane.Tab;

import java.awt.GridBagLayout;
import javax.swing.JButton;
import java.awt.event.ActionListener;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.awt.event.ActionEvent;

import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.awt.Color;

import javax.swing.border.TitledBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListModel;
import javax.swing.border.LineBorder;
import javax.swing.border.EtchedBorder;
import javax.swing.SwingConstants;

public final class TableJoinDialog extends JFrame  {
	private static final long serialVersionUID = -1942939829003257445L;

	private DatabaseTabbedPane mDatabaseTabbedPane; 
	
	private JPanel panel;
	private GridBagLayout gbl_panel;
	private JPanel panelTableSelect;
	private JLabel lblTableSelectTableA;
	private JLabel lblTableSelectTableB;
	private JComboBox<String> choiceTableSelectA;
	private JComboBox<String> choiceTableSelectB;
	private JPanel panelTableA;
	private JList<String> listTableAExcludeColumns;
	private JList<String> listTableAIncludeColumns;
	private JButton btnTableAInclude;
	private JButton btnTableAExclude;
	private JButton btnTableAIncludeAll;
	private JButton btnTableAExcludeAll;
	private JPanel panelTableB;
	private JList<String> listTableBExcludeColumns;
	private JList<String> listTableBIncludeColumns;
	private JButton btnTableBInclude;
	private JButton btnTableBExclude;
	private JButton btnTableBIncludeAll;
	private JButton btnTableBExcludeAll;
	private JPanel panelJoinOperation;
	private JButton btnJoinOperationAddConstraint;
	private JTable tableJoinConstraints;
	private JButton btnJoinOperationRemoveSelected;
	private JLabel lblJoinJoinType;
	private JComboBox<String> choiceJoinOperationJoinType;
	private JPanel panelNameTable;
	private JLabel lblNameTableNameTable;
	private JTextField txtFieldNameTableNewTableName;
	private JButton btnJoinTable;
	private JComboBox<String> comboBoxJoinOperationTableA;
	private JComboBox<String> comboBoxJoinOperationTableB;
	
	
	@SuppressWarnings("serial")
	private static final HashMap<String, Database.Join.Type> JOIN_TO_SQL = new HashMap<String, Database.Join.Type>(){
		{
			put("LEFT INCLUSIVE", Join.Type.LEFT_INCLUSIVE);
			put("LEFT EXCLUSIVE", Join.Type.LEFT_EXCLUSIVE); 
			put("RIGHT INCLUSIVE", Join.Type.RIGHT_INCLUSIVE); 
			put("RIGHT EXCLUSIVE", Join.Type.RIGHT_EXCLUSIVE);
			put("FULL OUTER INCLUSIVE", Join.Type.FULL_OUTER_INCLUSIVE); 
			put("FULL OUTER EXCLUSIVE", Join.Type.FULL_OUTER_EXCLUSIVE); 
			put("INNER", Join.Type.INNER);
	    }
	};
	
	/** Closing the window only hides it, so the same dialog can be shown again. */
	@Override
	public void dispose() {
		this.clearForm();
		this.setVisible(false);
	}

	/** The constraint list is changed only with the Add and Remove buttons, never by typing. */
	private static DefaultTableModel readOnlyModel(Object[] columnNames) {
		return new DefaultTableModel(columnNames, 0) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCellEditable(int row, int column) {
				return false;
			}
		};
	}

	/** Really disposes the window (on application exit). */
	public void destroy() {
		super.dispose();
	}
	
	public TableJoinDialog(DatabaseTabbedPane pane) {
		setResizable(true);
		setAlwaysOnTop(true);
		setTitle("Join Table");
		getContentPane().setLayout(new BoxLayout(getContentPane(), BoxLayout.X_AXIS));
		
		panel = new JPanel();
		getContentPane().add(panel);
		GridBagLayout gbl_panel = new GridBagLayout();
		gbl_panel.columnWidths = new int[] {240, 0};
		gbl_panel.rowHeights = new int[] {0, 60, 60, 60, 40, 0};
		gbl_panel.columnWeights = new double[]{1.0, Double.MIN_VALUE};
		gbl_panel.rowWeights = new double[]{0.0, 1.0, 1.0, 1.0, 0.0, Double.MIN_VALUE};
		panel.setLayout(gbl_panel);
		
		panelTableSelect = new JPanel();
		panelTableSelect.setBorder(new TitledBorder(new EtchedBorder(EtchedBorder.LOWERED, new Color(255, 255, 255), new Color(160, 160, 160)), "1. Table Select", TitledBorder.LEADING, TitledBorder.TOP, null, new Color(0, 0, 0)));
		GridBagConstraints gbc_panelTableSelect = new GridBagConstraints();
		gbc_panelTableSelect.insets = new Insets(0, 0, 5, 0);
		gbc_panelTableSelect.fill = GridBagConstraints.BOTH;
		gbc_panelTableSelect.gridx = 0;
		gbc_panelTableSelect.gridy = 0;
		panel.add(panelTableSelect, gbc_panelTableSelect);
		GridBagLayout gbl_panelTableSelect = new GridBagLayout();
		gbl_panelTableSelect.columnWidths = new int[]{0, 0, 0};
		gbl_panelTableSelect.rowHeights = new int[]{0, 20, 0};
		gbl_panelTableSelect.columnWeights = new double[]{1.0, 1.0, Double.MIN_VALUE};
		gbl_panelTableSelect.rowWeights = new double[]{0.0, 0.0, Double.MIN_VALUE};
		panelTableSelect.setLayout(gbl_panelTableSelect);
		
		lblTableSelectTableA = new JLabel("Table A:");
		lblTableSelectTableA.setHorizontalAlignment(SwingConstants.LEFT);
		GridBagConstraints gbc_lblTableSelectTableA = new GridBagConstraints();
		gbc_lblTableSelectTableA.fill = GridBagConstraints.HORIZONTAL;
		gbc_lblTableSelectTableA.insets = new Insets(0, 0, 5, 5);
		gbc_lblTableSelectTableA.gridx = 0;
		gbc_lblTableSelectTableA.gridy = 0;
		panelTableSelect.add(lblTableSelectTableA, gbc_lblTableSelectTableA);
		
		lblTableSelectTableB = new JLabel("Table B:");
		lblTableSelectTableB.setHorizontalAlignment(SwingConstants.LEFT);
		GridBagConstraints gbc_lblTableSelectTableB = new GridBagConstraints();
		gbc_lblTableSelectTableB.fill = GridBagConstraints.HORIZONTAL;
		gbc_lblTableSelectTableB.insets = new Insets(0, 0, 5, 0);
		gbc_lblTableSelectTableB.gridx = 1;
		gbc_lblTableSelectTableB.gridy = 0;
		panelTableSelect.add(lblTableSelectTableB, gbc_lblTableSelectTableB);
		
		choiceTableSelectA = new JComboBox<>();
		choiceTableSelectA.setMaximumRowCount(999);
		GridBagConstraints gbc_choiceTableSelectA = new GridBagConstraints();
		gbc_choiceTableSelectA.fill = GridBagConstraints.BOTH;
		gbc_choiceTableSelectA.insets = new Insets(0, 0, 0, 5);
		gbc_choiceTableSelectA.gridx = 0;
		gbc_choiceTableSelectA.gridy = 1;
		panelTableSelect.add(choiceTableSelectA, gbc_choiceTableSelectA);
		
		choiceTableSelectB = new JComboBox<>();
		choiceTableSelectB.setMaximumRowCount(999);
		GridBagConstraints gbc_choiceTableSelectB = new GridBagConstraints();
		gbc_choiceTableSelectB.fill = GridBagConstraints.BOTH;
		gbc_choiceTableSelectB.gridx = 1;
		gbc_choiceTableSelectB.gridy = 1;
		panelTableSelect.add(choiceTableSelectB, gbc_choiceTableSelectB);
		
		panelTableA = new JPanel();
		panelTableA.setBorder(new TitledBorder(new EtchedBorder(EtchedBorder.LOWERED, new Color(255, 255, 255), new Color(160, 160, 160)), "2. Table A", TitledBorder.LEADING, TitledBorder.TOP, null, new Color(0, 0, 0)));
		GridBagConstraints gbc_panelTableA = new GridBagConstraints();
		gbc_panelTableA.fill = GridBagConstraints.BOTH;
		gbc_panelTableA.insets = new Insets(0, 0, 5, 0);
		gbc_panelTableA.gridx = 0;
		gbc_panelTableA.gridy = 1;
		panel.add(panelTableA, gbc_panelTableA);
		GridBagLayout gbl_panelTableA = new GridBagLayout();
		gbl_panelTableA.columnWidths = new int[] {30, 30, 30};
		gbl_panelTableA.rowHeights = new int[]{0, 20, 20, 0, 20, 0};
		gbl_panelTableA.columnWeights = new double[]{1.0, 0.0, 1.0};
		gbl_panelTableA.rowWeights = new double[]{1.0, 0.0, 0.0, 1.0, 0.0, Double.MIN_VALUE};
		panelTableA.setLayout(gbl_panelTableA);
		
		listTableAExcludeColumns = new JList<>();
		listTableAExcludeColumns.setBorder(new LineBorder(Color.DARK_GRAY));
		GridBagConstraints gbc_listTableAExcludeColumns = new GridBagConstraints();
		gbc_listTableAExcludeColumns.gridheight = 4;
		gbc_listTableAExcludeColumns.insets = new Insets(0, 0, 5, 5);
		gbc_listTableAExcludeColumns.fill = GridBagConstraints.BOTH;
		gbc_listTableAExcludeColumns.gridx = 0;
		gbc_listTableAExcludeColumns.gridy = 0;
		panelTableA.add(listTableAExcludeColumns, gbc_listTableAExcludeColumns);
		
		listTableAIncludeColumns = new JList<>();
		listTableAIncludeColumns.setBorder(new LineBorder(Color.DARK_GRAY));
		GridBagConstraints gbc_listTableAIncludeColumns = new GridBagConstraints();
		gbc_listTableAIncludeColumns.gridheight = 4;
		gbc_listTableAIncludeColumns.insets = new Insets(0, 0, 5, 0);
		gbc_listTableAIncludeColumns.fill = GridBagConstraints.BOTH;
		gbc_listTableAIncludeColumns.gridx = 2;
		gbc_listTableAIncludeColumns.gridy = 0;
		panelTableA.add(listTableAIncludeColumns, gbc_listTableAIncludeColumns);
		
		btnTableAInclude = new JButton(">>");
		GridBagConstraints gbc_btnTableAInclude = new GridBagConstraints();
		gbc_btnTableAInclude.fill = GridBagConstraints.BOTH;
		gbc_btnTableAInclude.insets = new Insets(0, 0, 5, 5);
		gbc_btnTableAInclude.gridx = 1;
		gbc_btnTableAInclude.gridy = 1;
		panelTableA.add(btnTableAInclude, gbc_btnTableAInclude);
		
		btnTableAExclude = new JButton("<<");
		GridBagConstraints gbc_btnTableAExclude = new GridBagConstraints();
		gbc_btnTableAExclude.fill = GridBagConstraints.BOTH;
		gbc_btnTableAExclude.insets = new Insets(0, 0, 5, 5);
		gbc_btnTableAExclude.gridx = 1;
		gbc_btnTableAExclude.gridy = 2;
		panelTableA.add(btnTableAExclude, gbc_btnTableAExclude);
		
		btnTableAIncludeAll = new JButton("Add All");
		btnTableAIncludeAll.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
			}
		});
		GridBagConstraints gbc_btnTableAIncludeAll = new GridBagConstraints();
		gbc_btnTableAIncludeAll.fill = GridBagConstraints.HORIZONTAL;
		gbc_btnTableAIncludeAll.insets = new Insets(0, 0, 0, 5);
		gbc_btnTableAIncludeAll.gridx = 0;
		gbc_btnTableAIncludeAll.gridy = 4;
		panelTableA.add(btnTableAIncludeAll, gbc_btnTableAIncludeAll);
		
		btnTableAExcludeAll = new JButton("Remove All");
		GridBagConstraints gbc_btnTableAExcludeAll = new GridBagConstraints();
		gbc_btnTableAExcludeAll.fill = GridBagConstraints.BOTH;
		gbc_btnTableAExcludeAll.gridx = 2;
		gbc_btnTableAExcludeAll.gridy = 4;
		panelTableA.add(btnTableAExcludeAll, gbc_btnTableAExcludeAll);
		
		panelTableB = new JPanel();
		panelTableB.setBorder(new TitledBorder(new EtchedBorder(EtchedBorder.LOWERED, new Color(255, 255, 255), new Color(160, 160, 160)), "3. Table B", TitledBorder.LEADING, TitledBorder.TOP, null, new Color(0, 0, 0)));
		GridBagConstraints gbc_panelTableB = new GridBagConstraints();
		gbc_panelTableB.insets = new Insets(0, 0, 5, 0);
		gbc_panelTableB.fill = GridBagConstraints.BOTH;
		gbc_panelTableB.gridx = 0;
		gbc_panelTableB.gridy = 2;
		panel.add(panelTableB, gbc_panelTableB);
		GridBagLayout gbl_panelTableB = new GridBagLayout();
		gbl_panelTableB.columnWidths = new int[] {30, 30, 30};
		gbl_panelTableB.rowHeights = new int[] {0, 20, 20, 0, 20};
		gbl_panelTableB.columnWeights = new double[]{1.0, 0.0, 1.0};
		gbl_panelTableB.rowWeights = new double[]{1.0, 0.0, 0.0, 1.0, 0.0};
		panelTableB.setLayout(gbl_panelTableB);
		
		listTableBExcludeColumns = new JList<>();
		listTableBExcludeColumns.setBorder(new LineBorder(Color.DARK_GRAY));
		GridBagConstraints gbc_listTableBExcludeColumns = new GridBagConstraints();
		gbc_listTableBExcludeColumns.gridheight = 4;
		gbc_listTableBExcludeColumns.insets = new Insets(0, 0, 5, 5);
		gbc_listTableBExcludeColumns.fill = GridBagConstraints.BOTH;
		gbc_listTableBExcludeColumns.gridx = 0;
		gbc_listTableBExcludeColumns.gridy = 0;
		panelTableB.add(listTableBExcludeColumns, gbc_listTableBExcludeColumns);
		
		listTableBIncludeColumns = new JList<>();
		listTableBIncludeColumns.setBorder(new LineBorder(Color.DARK_GRAY));
		GridBagConstraints gbc_listTableBIncludeColumns = new GridBagConstraints();
		gbc_listTableBIncludeColumns.gridheight = 4;
		gbc_listTableBIncludeColumns.insets = new Insets(0, 0, 5, 0);
		gbc_listTableBIncludeColumns.fill = GridBagConstraints.BOTH;
		gbc_listTableBIncludeColumns.gridx = 2;
		gbc_listTableBIncludeColumns.gridy = 0;
		panelTableB.add(listTableBIncludeColumns, gbc_listTableBIncludeColumns);
		
		btnTableBInclude = new JButton(">>");
		GridBagConstraints gbc_btnTableBInclude = new GridBagConstraints();
		gbc_btnTableBInclude.fill = GridBagConstraints.VERTICAL;
		gbc_btnTableBInclude.insets = new Insets(0, 0, 5, 5);
		gbc_btnTableBInclude.gridx = 1;
		gbc_btnTableBInclude.gridy = 1;
		panelTableB.add(btnTableBInclude, gbc_btnTableBInclude);
		
		btnTableBExclude = new JButton("<<");
		GridBagConstraints gbc_btnTableBExclude = new GridBagConstraints();
		gbc_btnTableBExclude.fill = GridBagConstraints.VERTICAL;
		gbc_btnTableBExclude.insets = new Insets(0, 0, 5, 5);
		gbc_btnTableBExclude.gridx = 1;
		gbc_btnTableBExclude.gridy = 2;
		panelTableB.add(btnTableBExclude, gbc_btnTableBExclude);
		
		btnTableBIncludeAll = new JButton("Add All");
		btnTableBIncludeAll.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
			}
		});
		GridBagConstraints gbc_btnTableBIncludeAll = new GridBagConstraints();
		gbc_btnTableBIncludeAll.fill = GridBagConstraints.BOTH;
		gbc_btnTableBIncludeAll.insets = new Insets(0, 0, 0, 5);
		gbc_btnTableBIncludeAll.gridx = 0;
		gbc_btnTableBIncludeAll.gridy = 4;
		panelTableB.add(btnTableBIncludeAll, gbc_btnTableBIncludeAll);
		
		btnTableBExcludeAll = new JButton("Remove All");
		GridBagConstraints gbc_btnTableBExcludeAll = new GridBagConstraints();
		gbc_btnTableBExcludeAll.fill = GridBagConstraints.BOTH;
		gbc_btnTableBExcludeAll.gridx = 2;
		gbc_btnTableBExcludeAll.gridy = 4;
		panelTableB.add(btnTableBExcludeAll, gbc_btnTableBExcludeAll);
		
		panelJoinOperation = new JPanel();
		GridBagConstraints gbc_panelJoinOperation = new GridBagConstraints();
		gbc_panelJoinOperation.insets = new Insets(0, 0, 5, 0);
		gbc_panelJoinOperation.fill = GridBagConstraints.BOTH;
		gbc_panelJoinOperation.gridx = 0;
		gbc_panelJoinOperation.gridy = 3;
		panel.add(panelJoinOperation, gbc_panelJoinOperation);
		panelJoinOperation.setBorder(new TitledBorder(new EtchedBorder(EtchedBorder.LOWERED, new Color(255, 255, 255), new Color(160, 160, 160)), "4. Join Operation", TitledBorder.LEADING, TitledBorder.TOP, null, new Color(0, 0, 0)));

		GridBagLayout gbl_panelJoinOperation = new GridBagLayout();
		gbl_panelJoinOperation.columnWidths = new int[] {30};
		gbl_panelJoinOperation.rowHeights = new int[] {20, 20, 0, 20, 30};
		gbl_panelJoinOperation.columnWeights = new double[]{1.0, 1.0, 0.0};
		gbl_panelJoinOperation.rowWeights = new double[]{0.0, 0.0, 1.0, 0.0, 0.0};
		panelJoinOperation.setLayout(gbl_panelJoinOperation);
		
		btnJoinOperationAddConstraint = new JButton("Add Constraint (=)");
		btnJoinOperationAddConstraint.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
			}
		});
		
		comboBoxJoinOperationTableA = new JComboBox<>();
		GridBagConstraints gbc_comboBoxJoinOperationTableA = new GridBagConstraints();
		gbc_comboBoxJoinOperationTableA.insets = new Insets(0, 0, 5, 5);
		gbc_comboBoxJoinOperationTableA.fill = GridBagConstraints.HORIZONTAL;
		gbc_comboBoxJoinOperationTableA.gridx = 0;
		gbc_comboBoxJoinOperationTableA.gridy = 0;
		panelJoinOperation.add(comboBoxJoinOperationTableA, gbc_comboBoxJoinOperationTableA);
		
		comboBoxJoinOperationTableB = new JComboBox<>();
		GridBagConstraints gbc_comboBoxJoinOperationTableB = new GridBagConstraints();
		gbc_comboBoxJoinOperationTableB.insets = new Insets(0, 0, 5, 5);
		gbc_comboBoxJoinOperationTableB.fill = GridBagConstraints.HORIZONTAL;
		gbc_comboBoxJoinOperationTableB.gridx = 1;
		gbc_comboBoxJoinOperationTableB.gridy = 0;
		panelJoinOperation.add(comboBoxJoinOperationTableB, gbc_comboBoxJoinOperationTableB);
		GridBagConstraints gbc_btnJoinOperationAddConstraint = new GridBagConstraints();
		gbc_btnJoinOperationAddConstraint.fill = GridBagConstraints.VERTICAL;
		gbc_btnJoinOperationAddConstraint.insets = new Insets(0, 0, 5, 0);
		gbc_btnJoinOperationAddConstraint.gridx = 2;
		gbc_btnJoinOperationAddConstraint.gridy = 0;
		panelJoinOperation.add(btnJoinOperationAddConstraint, gbc_btnJoinOperationAddConstraint);
		
		tableJoinConstraints = new JTable() {
	        private static final long serialVersionUID = 1L;

	        public boolean isCellEditable(int row, int column) {                
	                return false;               
	        };
	    };
		tableJoinConstraints.setBorder(new LineBorder(Color.DARK_GRAY));
		GridBagConstraints gbc_tableJoinConstraints = new GridBagConstraints();
		gbc_tableJoinConstraints.gridheight = 4;
		gbc_tableJoinConstraints.gridwidth = 2;
		gbc_tableJoinConstraints.insets = new Insets(0, 0, 0, 5);
		gbc_tableJoinConstraints.fill = GridBagConstraints.BOTH;
		gbc_tableJoinConstraints.gridx = 0;
		gbc_tableJoinConstraints.gridy = 1;
		panelJoinOperation.add(tableJoinConstraints, gbc_tableJoinConstraints);
		
		btnJoinOperationRemoveSelected = new JButton("Remove Selected");
		GridBagConstraints gbc_btnJoinOperationRemoveSelected = new GridBagConstraints();
		gbc_btnJoinOperationRemoveSelected.insets = new Insets(0, 0, 5, 0);
		gbc_btnJoinOperationRemoveSelected.fill = GridBagConstraints.BOTH;
		gbc_btnJoinOperationRemoveSelected.gridx = 2;
		gbc_btnJoinOperationRemoveSelected.gridy = 1;
		panelJoinOperation.add(btnJoinOperationRemoveSelected, gbc_btnJoinOperationRemoveSelected);
		
		lblJoinJoinType = new JLabel("Join Type:");
		lblJoinJoinType.setHorizontalAlignment(SwingConstants.LEFT);
		GridBagConstraints gbc_lblJoinJoinType = new GridBagConstraints();
		gbc_lblJoinJoinType.fill = GridBagConstraints.BOTH;
		gbc_lblJoinJoinType.insets = new Insets(0, 0, 5, 0);
		gbc_lblJoinJoinType.gridx = 2;
		gbc_lblJoinJoinType.gridy = 3;
		panelJoinOperation.add(lblJoinJoinType, gbc_lblJoinJoinType);
		
		choiceJoinOperationJoinType = new JComboBox<>();
		choiceJoinOperationJoinType.setEnabled(false);
		GridBagConstraints gbc_choiceJoinOperationJoinType = new GridBagConstraints();
		gbc_choiceJoinOperationJoinType.fill = GridBagConstraints.HORIZONTAL;
		gbc_choiceJoinOperationJoinType.gridx = 2;
		gbc_choiceJoinOperationJoinType.gridy = 4;
		panelJoinOperation.add(choiceJoinOperationJoinType, gbc_choiceJoinOperationJoinType);
		
		panelNameTable = new JPanel();
		panelNameTable.setBorder(new TitledBorder(null, "5. Name Table", TitledBorder.LEADING, TitledBorder.TOP, null, null));
		GridBagConstraints gbc_panelNameTable = new GridBagConstraints();
		gbc_panelNameTable.fill = GridBagConstraints.BOTH;
		gbc_panelNameTable.gridx = 0;
		gbc_panelNameTable.gridy = 4;
		panel.add(panelNameTable, gbc_panelNameTable);
		GridBagLayout gbl_panelNameTable = new GridBagLayout();
		gbl_panelNameTable.columnWidths = new int[]{50, 0, 50, 0};
		gbl_panelNameTable.rowHeights = new int[]{0, 0};
		gbl_panelNameTable.columnWeights = new double[]{0.0, 1.0, 0.0, Double.MIN_VALUE};
		gbl_panelNameTable.rowWeights = new double[]{0.0, Double.MIN_VALUE};
		panelNameTable.setLayout(gbl_panelNameTable);
		
		lblNameTableNameTable = new JLabel("New Table Name:");
		lblNameTableNameTable.setHorizontalAlignment(SwingConstants.LEFT);
		GridBagConstraints gbc_lblNameTableNameTable = new GridBagConstraints();
		gbc_lblNameTableNameTable.insets = new Insets(0, 0, 0, 5);
		gbc_lblNameTableNameTable.gridx = 0;
		gbc_lblNameTableNameTable.gridy = 0;
		panelNameTable.add(lblNameTableNameTable, gbc_lblNameTableNameTable);
		
		txtFieldNameTableNewTableName = new JTextField();
		GridBagConstraints gbc_txtFieldNameTableNewTableName = new GridBagConstraints();
		gbc_txtFieldNameTableNewTableName.fill = GridBagConstraints.HORIZONTAL;
		gbc_txtFieldNameTableNewTableName.insets = new Insets(0, 0, 0, 5);
		gbc_txtFieldNameTableNewTableName.gridx = 1;
		gbc_txtFieldNameTableNewTableName.gridy = 0;
		panelNameTable.add(txtFieldNameTableNewTableName, gbc_txtFieldNameTableNewTableName);
		
		btnJoinTable = new JButton("Join Tables");
		GridBagConstraints gbc_btnJoinTable = new GridBagConstraints();
		gbc_btnJoinTable.fill = GridBagConstraints.BOTH;
		gbc_btnJoinTable.gridx = 2;
		gbc_btnJoinTable.gridy = 0;
		panelNameTable.add(btnJoinTable, gbc_btnJoinTable);
		btnJoinTable.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
			}
		});
		
		this.mDatabaseTabbedPane = pane;
		
		// Size to the content so nothing is cut off with larger fonts or other look-and-feels.
		pack();
		setMinimumSize(getSize());
		setSize(Math.max(getWidth(), 480), Math.max(getHeight(), 720));
		
		setIcon();
		setName("joinDialog");
		nameComponents();

		init();
		
	}
	
	/** Names used by the automated UI tests. */
	private void nameComponents() {
		choiceTableSelectA.setName("tableA");
		choiceTableSelectB.setName("tableB");
		listTableAExcludeColumns.setName("tableAExcluded");
		listTableAIncludeColumns.setName("tableAIncluded");
		btnTableAInclude.setName("tableAInclude");
		btnTableAExclude.setName("tableAExclude");
		btnTableAIncludeAll.setName("tableAIncludeAll");
		btnTableAExcludeAll.setName("tableAExcludeAll");
		listTableBExcludeColumns.setName("tableBExcluded");
		listTableBIncludeColumns.setName("tableBIncluded");
		btnTableBInclude.setName("tableBInclude");
		btnTableBExclude.setName("tableBExclude");
		btnTableBIncludeAll.setName("tableBIncludeAll");
		btnTableBExcludeAll.setName("tableBExcludeAll");
		comboBoxJoinOperationTableA.setName("constraintColumnA");
		comboBoxJoinOperationTableB.setName("constraintColumnB");
		btnJoinOperationAddConstraint.setName("addConstraint");
		tableJoinConstraints.setName("constraints");
		btnJoinOperationRemoveSelected.setName("removeConstraint");
		choiceJoinOperationJoinType.setName("joinType");
		txtFieldNameTableNewTableName.setName("newTableName");
		btnJoinTable.setName("joinTables");
	}

	private void setIcon() {
		java.awt.Image icon = Icons.appImage();
		if (icon != null) {
			this.setIconImage(icon);
		}
	}
	
	
	boolean canUpdateTxtNewTableName() {
		return choiceTableSelectA.getSelectedIndex() != -1 && choiceTableSelectB.getSelectedIndex() != -1;
	}
	
	void updateTxtNewTableName() {
		if(canUpdateTxtNewTableName()) {
			String tableA = choiceTableSelectA.getSelectedItem().toString();
			String tableB = choiceTableSelectB.getSelectedItem().toString();
			txtFieldNameTableNewTableName.setText(tableA + " and " + tableB);
		}
	}
	
	private class ChoiceTablePopupMenuListener implements PopupMenuListener {

		@Override
		public void popupMenuCanceled(PopupMenuEvent arg0) {
			// TODO Auto-generated method stub
			
		}

		@Override
		public void popupMenuWillBecomeInvisible(PopupMenuEvent arg0) {
			// TODO Auto-generated method stub
			
		}
		
		private boolean shouldSkipExclude(JComboBox<String> exclude) {
			// Both pickers always list every table. Hiding table A from picker B made the
			// list change under the mouse, and a table can be joined with itself.
			return true;
		}
		
		private ArrayList<String> getTableIdentifiers(){

			java.util.List<DatabaseTabbedPane.Tab> tabs = mDatabaseTabbedPane.getTabs();
			ArrayList<String> tableNames = new ArrayList<String>();
			for(int i = 0; i < tabs.size(); i++) {
				String tableName = tabs.get(i).getName();
				tableNames.add(tableName);
			}
			return tableNames;
		}
		
		private DefaultComboBoxModel<String> generateModel(JComboBox<String> exclude) {
			DefaultComboBoxModel<String> generatedModel = new DefaultComboBoxModel<>();
			
			ArrayList<String> tableNames = getTableIdentifiers();
			
			boolean skipExclude = shouldSkipExclude(exclude);
			if(skipExclude) {
			for(int i = 0; i < tableNames.size(); i++) {
				String possibleChoice = tableNames.get(i);
				generatedModel.addElement(new String(possibleChoice));
			}

			} else {
				boolean shouldExclude;
				String excludeString = exclude.getSelectedItem().toString();
				for(int i = 0; i < tableNames.size(); i++) {
					String possibleChoice = tableNames.get(i);
					shouldExclude = possibleChoice.equals(excludeString);
					if(!shouldExclude) {
						generatedModel.addElement(new String(possibleChoice));
					}
				}
			}
			return generatedModel;
		}
		
		private boolean sameItems(ListModel<String> a, ListModel<String> b) {
			if (a.getSize() != b.getSize()) {
				return false;
			}
			for (int i = 0; i < a.getSize(); i++) {
				if (!java.util.Objects.equals(a.getElementAt(i), b.getElementAt(i))) {
					return false;
				}
			}
			return true;
		}

		private boolean hasSelection(JComboBox<String> comboBox) {
			return comboBox.getSelectedIndex() != -1;
		}
		
		public void processChoice(JComboBox<String> choiceUpdate, JComboBox<String> choiceExclude) {
			DefaultComboBoxModel<String> updateModel = generateModel(choiceExclude);
			if (sameItems(choiceUpdate.getModel(), updateModel)) {
				return; // nothing changed; rebuilding would only disturb the current selection
			}
			boolean hadSelection = hasSelection(choiceUpdate);
			Object selectedItem =  choiceUpdate.getSelectedItem();
			// Rebuilding the list re-fires selection events; without this guard the
			// column lists of an already chosen table were reset every time a picker opened.
			mRefreshingChoices = true;
			try {
				choiceUpdate.setModel(updateModel);
				if (hadSelection && updateModel.getIndexOf(selectedItem) >= 0) {
					choiceUpdate.setSelectedItem(selectedItem);
				} else {
					choiceUpdate.setSelectedIndex(-1);
				}
			} finally {
				mRefreshingChoices = false;
			}
		}
		
		
		
		
		@Override
		public void popupMenuWillBecomeVisible(PopupMenuEvent arg0) {
			processChoice(choiceTableSelectA, choiceTableSelectB);
			processChoice(choiceTableSelectB, choiceTableSelectA);
		}
		
	};
	
	private class ChoiceTableSelectListener implements ItemListener {
			
		public JComboBox<String> mComboBoxToListenTo;
		public JComboBox<String> mComboBoxToListenToModify;
		public JList<String> mIncludeColumn;
		public JList<String> mExcludeColumn;
		
		public JButton mIncludeButton;
		public JButton mExcludeButton;
		public JButton mIncludeAllButton;
		public JButton mExcludeAllButton;
		
		public ChoiceTableSelectListener(JComboBox<String> comboBoxToListenTo, 
										 JComboBox<String> comboBoxToListenToModify,
										 JList<String> includeColumn, 
										 JList<String> excludeColumn,
										 JButton includeAllButton,
										 JButton excludeAllButton)
		{
			
			mComboBoxToListenTo = comboBoxToListenTo;
			mComboBoxToListenToModify = comboBoxToListenToModify;
			mIncludeColumn = includeColumn;
			mExcludeColumn = excludeColumn;
			mIncludeAllButton = includeAllButton;
			mExcludeAllButton = excludeAllButton;
		}
		
		@SuppressWarnings({ "unchecked", "rawtypes" })
		@Override
		public void itemStateChanged(ItemEvent e) {
			if (mRefreshingChoices) {
				return;
			}
            if(e.getStateChange() == ItemEvent.SELECTED){
                String selected = (String) e.getItem();
                Tab tab = mDatabaseTabbedPane.getTab(selected);
                
                assert(tab != null);
                
                String[] columns = tab.getColumnIdentifers();
                
                DefaultListModel<String> newExclude = new DefaultListModel<>(); 
                for(String column : columns) {
                	newExclude.addElement(column);
                }
                mExcludeColumn.setModel(newExclude);
                mIncludeColumn.setModel(new DefaultListModel<>());
                if (mChoiceTablePopupMenuListener != null) {
                	mChoiceTablePopupMenuListener.processChoice(mComboBoxToListenToModify, mComboBoxToListenTo);
                }

        		
        		mIncludeAllButton.setEnabled(true);
        		mExcludeAllButton.setEnabled(false);
            	
        		
        		
            }
            
            updateTxtNewTableName();
            
		}
		
	}

	private class ListTableButtonControlActionListener implements MouseListener {
		
		JList<String> mList;
		JButton mButton; 
		
		public ListTableButtonControlActionListener(JList<String> list, JButton btn){
			mList = list;
			mButton = btn;
		}

		@Override
		public void mouseClicked(MouseEvent arg0) {
			boolean enableBtn = !mList.isSelectionEmpty();
			mButton.setEnabled(enableBtn);
		}

		@Override
		public void mouseEntered(MouseEvent arg0) {
			
		}

		@Override
		public void mouseExited(MouseEvent arg0) {
		}

		@Override
		public void mousePressed(MouseEvent arg0) {
			boolean enableBtn = !mList.isSelectionEmpty();
			mButton.setEnabled(enableBtn);
		}

		@Override
		public void mouseReleased(MouseEvent arg0) {
			boolean enableBtn = !mList.isSelectionEmpty();
			mButton.setEnabled(enableBtn);
			
		}
		
		
		
	}
	
	private class ButtonMoveControlListTableActionListener implements ActionListener {
		
		private JList<String> mTo;
		private JButton mToButton;
		private JButton mToButtonAll;
		private JComboBox<String> mToComboBox;
		
		private JList<String> mFrom;
		private JButton mFromButton;
		private JButton mFromButtonAll;	
		private JComboBox<String> mFromComboBox;
		
		boolean mMoveSelectedMode;

		private boolean canSelectJoinType() {
			return 		listTableAIncludeColumns.getModel().getSize() > 0
					||  listTableBIncludeColumns.getModel().getSize() > 0;
		}
		
		public void updateComboBoxJoinType() {
			boolean enableComboBox = canSelectJoinType();
			choiceJoinOperationJoinType.setEnabled(enableComboBox);
		}
		
		private ButtonMoveControlListTableActionListener(
				JList<String> from, 
				JButton fromBtn, 
				JButton fromBtnAll, 
				JComboBox<String> fromComboBox, 
				JList<String> to, 
				JButton toBtn, 
				JButton toBtnAll, 
				JComboBox<String> toComboBox, 
				boolean moveSelectedMode){

			mFrom = from;
			mFromButton = fromBtn;
			mFromButtonAll = fromBtnAll;
			mFromComboBox = fromComboBox; 
			

			mTo = to;
			mToButton = toBtn;
			mToButtonAll = toBtnAll;
			mToComboBox = toComboBox;
			
			mMoveSelectedMode = moveSelectedMode;
		}
		
		private boolean moveSelectedMode() { return mMoveSelectedMode; }
		
		@Override
		public void actionPerformed(ActionEvent e) {
			
			if(moveSelectedMode()) {
				moveSelected();	
			} else {
				moveAll(); 
			}
			
			updateButtons();
			
			updateComboBoxes();
			
		}
		
		private DefaultComboBoxModel<String> addToComboBox(ListModel<String> listMode, DefaultComboBoxModel<String> comboBoxModel) {
			for(int i = 0; i < listMode.getSize(); i++) {
				String element = listMode.getElementAt(i);
				comboBoxModel.addElement(element);
			}
			return comboBoxModel;
		}
		
		private void insertIntoComboBox(JList<String> exclude, JList<String> include, JComboBox<String> comboBox) {
			DefaultComboBoxModel<String> newModel = new DefaultComboBoxModel<>(); 
			newModel = addToComboBox(exclude.getModel(), newModel);
			newModel = addToComboBox(include.getModel(), newModel);
			comboBox.setModel(newModel);
		}
		
		
		private void updateComboBoxes() {
			
			if(isListEmpty(listTableAIncludeColumns) && isListEmpty(listTableBIncludeColumns)) {
				comboBoxJoinOperationTableA.setEnabled(false);
				comboBoxJoinOperationTableA.setModel(new DefaultComboBoxModel<>());
				comboBoxJoinOperationTableB.setEnabled(false);
				comboBoxJoinOperationTableB.setModel(new DefaultComboBoxModel<>());
			} else {
				comboBoxJoinOperationTableA.setEnabled(true);
				insertIntoComboBox(listTableAIncludeColumns,listTableAExcludeColumns,comboBoxJoinOperationTableA);
				comboBoxJoinOperationTableB.setEnabled(true);
				insertIntoComboBox(listTableBIncludeColumns,listTableBExcludeColumns,comboBoxJoinOperationTableB);
			}
			
			updateComboBoxJoinType();
		}
		
		private void updateButtons() {
			boolean toBtnEnabled = !isListEmpty(mTo);
			mToButton.setEnabled(false);
			mToButtonAll.setEnabled(toBtnEnabled);
			
			boolean fromBtnEnabled = !isListEmpty(mFrom);
			mFromButton.setEnabled(false);
			mFromButtonAll.setEnabled(fromBtnEnabled);
		}
		
		private void moveSelected() {
			
			DefaultListModel<String> newFromModel = new DefaultListModel<>(); 
			DefaultListModel<String> newToModel = new DefaultListModel<>(); 
			
			int[] selectedIdx = mFrom.getSelectedIndices();
			
			ListModel<String> oldFromModel = mFrom.getModel();
			
			// add all existing cells to the to new to model
			ListModel<String> oldToModel = mTo.getModel();
			for(int i = 0; i < oldToModel.getSize(); i++) {
				String element = oldToModel.getElementAt(i);
				newToModel.addElement(element);
			}
			
			// add all selected cells to the new to model
			// add all non-selected cells to the new from model
			int j = 0;
			for(int i = 0; i < oldFromModel.getSize(); i++) {
				String element = oldFromModel.getElementAt(i);
				
				if(j < selectedIdx.length) {
					if(i == selectedIdx[j]) {
						newToModel.addElement(element);
						j++;
						continue;
					}
				}
				newFromModel.addElement(element);
			}
			
			// set the new to models
			mFrom.setModel(newFromModel);
			mTo.setModel(newToModel);
			
		}
		
		private void moveAll() {
			DefaultListModel<String> newFromModel = new DefaultListModel<>(); 
			DefaultListModel<String> newToModel = new DefaultListModel<>(); 
			
			ListModel<String> oldFromModel = mFrom.getModel();
			ListModel<String> oldToModel = mTo.getModel();
			
			// all all elements from old to model to new to model
			for(int i = 0; i < oldToModel.getSize(); i++) {
				String element = oldToModel.getElementAt(i);
				newToModel.addElement(element);
			}
			
			
			// all all elements from old from model to new model 
			for(int i = 0; i < oldFromModel.getSize(); i++) {
				String element = oldFromModel.getElementAt(i);
				newToModel.addElement(element);
			}
			
			// set the new to models
			mFrom.setModel(newFromModel);
			mTo.setModel(newToModel);
		}
		
		private boolean hasComboBox() {
			return mToComboBox != null;
		}
		
		private void insertListIntoComboBoxModel(JList<String> list, JComboBox<String> comboBox) {
			
			if(isListEmpty(list)) {
				comboBox.setEnabled(false);
				comboBox.setModel(new DefaultComboBoxModel<>());
			} else {
				comboBox.setEnabled(true);
				ListModel<String> oldListModel = list.getModel();
				DefaultComboBoxModel<String> newComboBoxModel = new DefaultComboBoxModel<>();
				for(int i = 0; i < oldListModel.getSize(); i++) {
					String element = oldListModel.getElementAt(i);
					newComboBoxModel.addElement(element);
				}
				
				comboBox.setModel(newComboBoxModel);
				comboBox.setSelectedIndex(-1);
			}
			
			
			
		}
		
		private boolean isListEmpty(JList<String> list) {
			return list.getModel().getSize() < 1; 
		}
		
	};
	
	private class ChoiceJoinOperationItemListener implements ItemListener {
		
		JComboBox<String> mComboBoxA;
		JComboBox<String> mComboBoxB;
		JComboBox<String> mComboBoxJoinType;
		JButton mBtnAddConstraint;
		
		ChoiceJoinOperationItemListener(JComboBox<String> comboBoxA, JComboBox<String> comboBoxB, JButton btnAddConstraint, JComboBox<String> comboBoxJoinType){
			mComboBoxA = comboBoxA;
			mComboBoxB = comboBoxB;
			mBtnAddConstraint = btnAddConstraint;
			mComboBoxJoinType = comboBoxJoinType;
		}
		
		private boolean hasBothSelected() {
			return mComboBoxA.getSelectedIndex() != -1 && mComboBoxB.getSelectedIndex() != -1;
		}
		
		private boolean hasSelectedJoinType() {
			return  mComboBoxJoinType.getSelectedIndex() != -1;
		}
		
		private boolean canAddConstraint() {
			return hasBothSelected() && hasSelectedJoinType();
		}
		
		@Override
		public void itemStateChanged(ItemEvent e) {
			mBtnAddConstraint.setEnabled(canAddConstraint());
		}
		
	}
	
	private class ChoiceListJoinType implements ActionListener {
		
		private JList<String> mListIncludeColumnsA;
		private JList<String> mListIncludeColumnsB;
		private JComboBox<String> mComboBoxJoinType; 
		
		public ChoiceListJoinType(JList<String> includeA, JList<String> includeB, JComboBox<String> joinType){
			mListIncludeColumnsA = includeA;
			mListIncludeColumnsB = includeB;
			mComboBoxJoinType = joinType; 
		}
		
		private boolean canSelectJoinType() {
			return 		mListIncludeColumnsA.getModel().getSize() > 0
					||  mListIncludeColumnsB.getModel().getSize() > 0;
		}
		
		@Override
		public void actionPerformed(ActionEvent arg0) {
			boolean enableComboBox = canSelectJoinType();
			mComboBoxJoinType.setEnabled(enableComboBox);
		}
		
	}
	
	private class ButtonAddConstraintActionListener implements ActionListener {
		
		public boolean hasSelection() {
			return comboBoxJoinOperationTableA.getSelectedIndex() != -1 && comboBoxJoinOperationTableA.getSelectedIndex() != -1;
		}
		
		public boolean hasTableModel() {
			return tableJoinConstraints.getColumnCount() == getNumColumns();
		}
		
		public String[] getColumnNames() {
			return new String[] {
				choiceTableSelectA.getSelectedItem().toString(),
				"Constraint",
				choiceTableSelectB.getSelectedItem().toString()
			};
		}
		
		public String[] getNewRow() {
			return new String[] {
				comboBoxJoinOperationTableA.getSelectedItem().toString(),
				" = ",
				comboBoxJoinOperationTableB.getSelectedItem().toString()
			};	
		}
		
		public int getNumColumns() {
			return 3;
		}
		@Override
		public void actionPerformed(ActionEvent arg0) {
				
			if(!hasTableModel()) {
				DefaultTableModel dtm = readOnlyModel(getColumnNames());
				tableJoinConstraints.setModel(dtm);
			}
			
			TableModel oldTableModel = tableJoinConstraints.getModel();
			DefaultTableModel newTableModel = readOnlyModel(getColumnNames());
			
			
			
			int numRows = oldTableModel.getRowCount();
			int numColumns = oldTableModel.getColumnCount();
			Object[] newRow = getNewRow();
			for(int iRow = 0; iRow < numRows; iRow++) {	
				Object[] row = new Object[numColumns]; 
				
				// copy row
				for(int iCol = 0; iCol < numColumns; iCol++) {
					row[iCol] = oldTableModel.getValueAt(iRow, iCol);
				}
				
				// check row does not equal to new row
				if(!Arrays.equals(row, newRow)) {
					newTableModel.insertRow(0, row);
				}
					
			}
			
			newTableModel.insertRow(0, newRow);
			tableJoinConstraints.setModel(newTableModel);
			
			if(newTableModel.getRowCount() > 0) {
				tableJoinConstraints.setEnabled(true);
				txtFieldNameTableNewTableName.setEnabled(true);
				
				btnJoinTable.setEnabled(true);
			}
		}
		
	}
	
	private class TextFieldNewTableNameKeyListener implements KeyListener {

		@Override
		public void keyPressed(KeyEvent arg0) {
			// TODO Auto-generated method stub
			
		}

		@Override
		public void keyReleased(KeyEvent arg0) {
			if(txtFieldNameTableNewTableName.isEnabled()) {
				String textInField = txtFieldNameTableNewTableName.getText();
				boolean enableJoinTable = !textInField.isEmpty();
				btnJoinTable.setEnabled(enableJoinTable);
			}
		}

		@Override
		public void keyTyped(KeyEvent arg0) {
			// TODO Auto-generated method stub
			
		}
		
	}
	
	
	
	private class ButtonJoinTableActionListener implements ActionListener {
		
		String getTableName() {
			return txtFieldNameTableNewTableName.getText();
		}
		
		Tab getTabA() {
			String selectedA = choiceTableSelectA.getSelectedItem().toString();
			return mDatabaseTabbedPane.getTab(selectedA);
		}
		
		String[] getElements(ListModel<String> listModel) {
			
			int size = listModel.getSize();
			String[] elements = new String[size];
			for(int i = 0; i < size; i++) {
				String element = listModel.getElementAt(i);
				elements[i] = element; 
			}
			
			return elements;
		}
		
		String[] getTabASelect() {
			Tab tabA = getTabA();
			ListModel<String> aModel = listTableAIncludeColumns.getModel();
			String[] aSelect = getElements(aModel);
			return aSelect; 
		}
		
		String[] getTableConstraintsColumn(int col) {
			TableModel tableModel = tableJoinConstraints.getModel();
			int numRows = tableModel.getRowCount();
			String[] column = new String[numRows];
			for(int i = 0; i < numRows; i++) {
				String cell = (String) tableModel.getValueAt(i, col);
				column[i] = cell; 
			}
			return column;
		}
		
		String[] getTabAKey() {
			Tab tabA = getTabA();
			String[] aKey = getTableConstraintsColumn(0);
			return aKey;
		}
		
		Tab getTabB() {
			String selectedB = choiceTableSelectB.getSelectedItem().toString();
			return mDatabaseTabbedPane.getTab(selectedB);
		}
		
		String[] getTabBSelect() {
			Tab tabB = getTabB();
			ListModel<String> bModel = listTableBIncludeColumns.getModel();
			String[] bSelect = getElements(bModel);
			return bSelect; 
		}
		
		String[] getTabBKey() {
			Tab tabB = getTabB();
			String[] bKey = getTableConstraintsColumn(2);
			return bKey;
		}
		
		Database.Join.Type getJoinType(){
			String selectedString = (String) choiceJoinOperationJoinType.getSelectedItem();
			return JOIN_TO_SQL.get(selectedString);
		}
		
		@Override
		public void actionPerformed(ActionEvent arg0) {

			String tableName = getTableName();
			Tab tabA = getTabA();
			String[] tabASelect = getTabASelect();
			String[] tabAKey = getTabAKey();
			
			Tab tabB = getTabB();
			String[] tabBSelect = getTabBSelect();
			String[] tabBKey = getTabBKey();
			
			Database.Join.Type joinType = getJoinType();
			
			mDatabaseTabbedPane.addJoinOperations
				(tableName, tabA, tabASelect, tabAKey, tabB, tabBSelect, tabBKey, joinType);
			
			clearForm();
			
		}
		
	}
	
	public void clearForm() {
		// Stage 1
		choiceTableSelectA.setSelectedIndex(-1);
		choiceTableSelectB.setSelectedIndex(-1);
		
		// Stage 2
		btnTableAInclude.setEnabled(false);
		btnTableAExclude.setEnabled(false);
		btnTableAIncludeAll.setEnabled(false);
		btnTableAExcludeAll.setEnabled(false);
		btnTableBInclude.setEnabled(false);
		btnTableBExclude.setEnabled(false);
		btnTableBIncludeAll.setEnabled(false);
		btnTableBExcludeAll.setEnabled(false);
		
		// Stage 3 
		this.listTableAExcludeColumns.setModel(new DefaultListModel<>());
		this.listTableAIncludeColumns.setModel(new DefaultListModel<>());
		this.listTableBExcludeColumns.setModel(new DefaultListModel<>());
		this.listTableBIncludeColumns.setModel(new DefaultListModel<>());
		
		// Stage 4
		choiceJoinOperationJoinType.setSelectedIndex(-1);
		choiceJoinOperationJoinType.setEnabled(false);
		tableJoinConstraints.setModel(new DefaultTableModel());
		comboBoxJoinOperationTableA.setModel(new DefaultComboBoxModel<>());
		comboBoxJoinOperationTableA.setSelectedIndex(-1);
		comboBoxJoinOperationTableA.setEnabled(false);
		comboBoxJoinOperationTableB.setModel(new DefaultComboBoxModel<>());
		comboBoxJoinOperationTableB.setSelectedIndex(-1);
		comboBoxJoinOperationTableB.setEnabled(false);
		btnJoinOperationAddConstraint.setEnabled(false);
		btnJoinOperationRemoveSelected.setEnabled(false);
		
		// Stage 5
		txtFieldNameTableNewTableName.setText("");
		txtFieldNameTableNewTableName.setEnabled(false);
		btnJoinTable.setEnabled(false);
		tableJoinConstraints.setEnabled(false);
		tableJoinConstraints.setRowSelectionAllowed(true);
		tableJoinConstraints.setColumnSelectionAllowed(false);

		// Fill the table pickers now, not only when their popup opens, so they can be
		// used from the keyboard (and by automated tests).
		if (mChoiceTablePopupMenuListener != null) {
			mChoiceTablePopupMenuListener.popupMenuWillBecomeVisible(null);
		}
	}
	
	private ChoiceTableSelectListener mChoiceSelectTableASelectListener;
	private ChoiceTableSelectListener mChoiceSelectTableBSelectListener;
	
	private ListTableButtonControlActionListener mListTableAIncludeColumnButtonControlActionListener;
	private ListTableButtonControlActionListener mListTableAExcludeColumnButtonControlActionListener;
	
	private ListTableButtonControlActionListener mListTableBIncludeColumnButtonControlActionListener;
	private ListTableButtonControlActionListener mListTableBExcludeColumnButtonControlActionListener;

	private ButtonMoveControlListTableActionListener mButtonTableAIncludeControlListActionListener;
	private ButtonMoveControlListTableActionListener mButtonTableAExcludeControlListActionListener;
	private ButtonMoveControlListTableActionListener mButtonTableBIncludeControlListActionListener;
	private ButtonMoveControlListTableActionListener mButtonTableBExcludeControlListActionListener;
	
	private ButtonMoveControlListTableActionListener mButtonTableAIncludeAllControlListActionListener;
	private ButtonMoveControlListTableActionListener mButtonTableAExcludeAllControlListActionListener; 
	private ButtonMoveControlListTableActionListener mButtonTableBIncludeAllControlListActionListener;
	private ButtonMoveControlListTableActionListener mButtonTableBExcludeAllControlListActionListener; 
	
	private JComboBox<String> mComboBoxJoinTypeItemListener;
	private JComboBox<String> mComboBoxJoinOperationTableAItemListener;
	private JComboBox<String> mComboBoxJoinOperationTableBActionListener;
	
	private ChoiceJoinOperationItemListener mComboBoxJoinOperationTableItemListener;

	private ChoiceListJoinType mListIncludeExcludeJoinTypeAddConstraintActionListener;
	
	private ButtonAddConstraintActionListener mButtonAddConstraintActionListener;
	
	private TextFieldNewTableNameKeyListener mTextFieldNewTableNameKeyListener; 
	
	private ChoiceTablePopupMenuListener mChoiceTablePopupMenuListener;

	/** True while the table pickers are being rebuilt, so their selection events are ignored. */
	private boolean mRefreshingChoices;
	
	private ButtonJoinTableActionListener mButtonJoinTableActionListener;
	
	private class ConstraintTableListSelectionListener implements ListSelectionListener {
		@Override
		public void valueChanged(ListSelectionEvent e) {
			
			if(tableJoinConstraints.getSelectedRowCount() > 0) {
				btnJoinOperationRemoveSelected.setEnabled(true);
			} else {
				btnJoinOperationRemoveSelected.setEnabled(false);
			}
			
		}
	}
	
	private class ConstraintTableContainerListener implements ContainerListener {
		
		public void update() {
			if(tableJoinConstraints.getRowCount() > 0) {
				tableJoinConstraints.setEnabled(true);
				btnJoinTable.setEnabled(false);
				txtFieldNameTableNewTableName.setEnabled(false);
			} else {
				tableJoinConstraints.setEnabled(false);
				btnJoinTable.setEnabled(false);
				txtFieldNameTableNewTableName.setEnabled(false);
			}
			
		}
		
		@Override
		public void componentAdded(ContainerEvent e) {
			update();
		}

		@Override
		public void componentRemoved(ContainerEvent e) {
			update();
		}
	}

	private class JoinOperationRemoveSelectActionListener implements ActionListener {

		private boolean contains(int find, int[] array) {
			for(int i : array) {
				if(i == find) {
					return true;
				}
			}
			return false;
		}
		@Override
		public void actionPerformed(ActionEvent e) {
			int[] rows = tableJoinConstraints.getSelectedRows();
			if (rows.length == 0)
				return;

			TableModel oldTableModel = tableJoinConstraints.getModel();
			Object[] columnNames = new Object[oldTableModel.getColumnCount()];
			for (int iCol = 0; iCol < columnNames.length; iCol++) {
				columnNames[iCol] = oldTableModel.getColumnName(iCol);
			}
			DefaultTableModel newTableModel = readOnlyModel(columnNames);
			for (int iRow = 0; iRow < oldTableModel.getRowCount(); iRow++) {
				int modelRow = iRow;
				if (!contains(tableJoinConstraints.convertRowIndexToView(modelRow), rows)) {
					Object[] newRow = new Object[columnNames.length];
					for (int iCol = 0; iCol < columnNames.length; iCol++) {
						newRow[iCol] = oldTableModel.getValueAt(modelRow, iCol);
					}
					newTableModel.addRow(newRow);
				}
			}
			tableJoinConstraints.setModel(newTableModel);

			boolean enableJoinTable = newTableModel.getRowCount() > 0;
			tableJoinConstraints.setEnabled(enableJoinTable);
			txtFieldNameTableNewTableName.setEnabled(enableJoinTable);
			btnJoinTable.setEnabled(enableJoinTable && !txtFieldNameTableNewTableName.getText().isEmpty());
			btnJoinOperationRemoveSelected.setEnabled(false);
		}
	}
	
	void init() {
		
		// Pre Stage 1 
		choiceTableSelectA.setSelectedIndex(-1);
		choiceTableSelectB.setSelectedIndex(-1);
		
		// Stage 1 
		mChoiceSelectTableASelectListener = new ChoiceTableSelectListener(
				choiceTableSelectA, 
				choiceTableSelectB, 
				listTableAIncludeColumns, 
				listTableAExcludeColumns,
				btnTableAIncludeAll,
				btnTableAExcludeAll);
		choiceTableSelectA.addItemListener(mChoiceSelectTableASelectListener);
		
		mChoiceSelectTableBSelectListener = new ChoiceTableSelectListener(
				choiceTableSelectB, 
				choiceTableSelectA, 
				listTableBIncludeColumns, 
				listTableBExcludeColumns,
				btnTableBIncludeAll,
				btnTableBExcludeAll);
		choiceTableSelectB.addItemListener(mChoiceSelectTableBSelectListener);
		
		mChoiceTablePopupMenuListener = new ChoiceTablePopupMenuListener();
		choiceTableSelectA.addPopupMenuListener(new ChoiceTablePopupMenuListener());
		choiceTableSelectB.addPopupMenuListener(new ChoiceTablePopupMenuListener());
		

		// Stage 2	
		// Mouse Listeners for the selection columns
		mListTableAExcludeColumnButtonControlActionListener = 
				new ListTableButtonControlActionListener(listTableAExcludeColumns, btnTableAInclude);
		listTableAExcludeColumns.addMouseListener(mListTableAExcludeColumnButtonControlActionListener);
		
		mListTableAIncludeColumnButtonControlActionListener = 
				new ListTableButtonControlActionListener(listTableAIncludeColumns, btnTableAExclude);
		listTableAIncludeColumns.addMouseListener(mListTableAIncludeColumnButtonControlActionListener);
		
		mListTableBExcludeColumnButtonControlActionListener = 
				new ListTableButtonControlActionListener(listTableBExcludeColumns, btnTableBInclude);
		listTableBExcludeColumns.addMouseListener(mListTableBExcludeColumnButtonControlActionListener);
		
		mListTableBIncludeColumnButtonControlActionListener = 
				new ListTableButtonControlActionListener(listTableBIncludeColumns, btnTableBExclude);
		listTableBIncludeColumns.addMouseListener(mListTableBIncludeColumnButtonControlActionListener);
		
		// Select Include/Exclude "<<" and ">>", as well as Include/Exclude all "Add All" and "Remove All"
		mButtonTableAIncludeControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableAExcludeColumns,
						btnTableAInclude,
						btnTableAIncludeAll,
						null,
						listTableAIncludeColumns,
						btnTableAExclude,
						btnTableAExcludeAll,
						comboBoxJoinOperationTableA,
						true);
		btnTableAInclude.addActionListener(mButtonTableAIncludeControlListActionListener);
		
		mButtonTableAExcludeControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableAIncludeColumns,
						btnTableAExclude,
						btnTableAExcludeAll,
						comboBoxJoinOperationTableA,
						listTableAExcludeColumns,
						btnTableAInclude,
						btnTableAIncludeAll,
						null,
						true);
		btnTableAExclude.addActionListener(mButtonTableAExcludeControlListActionListener);
		
		mButtonTableBIncludeControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableBExcludeColumns,
						btnTableBInclude,
						btnTableBIncludeAll,
						null,
						listTableBIncludeColumns,
						btnTableBExclude,
						btnTableBExcludeAll,
						comboBoxJoinOperationTableB,
						true);
		btnTableBInclude.addActionListener(mButtonTableBIncludeControlListActionListener);
		
		mButtonTableBExcludeControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableBIncludeColumns,
						btnTableBExclude,
						btnTableBExcludeAll,
						comboBoxJoinOperationTableB,
						listTableBExcludeColumns,
						btnTableBInclude,
						btnTableBIncludeAll,
						null,
						true);
		btnTableBExclude.addActionListener(mButtonTableBExcludeControlListActionListener);
		
		mButtonTableAIncludeAllControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableAExcludeColumns,
						btnTableAInclude,
						btnTableAIncludeAll,
						null,
						listTableAIncludeColumns,
						btnTableAExclude,
						btnTableAExcludeAll,
						comboBoxJoinOperationTableA,
						false);
		btnTableAIncludeAll.addActionListener(mButtonTableAIncludeAllControlListActionListener);
		
		mButtonTableAExcludeAllControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableAIncludeColumns,
						btnTableAExclude,
						btnTableAExcludeAll,
						comboBoxJoinOperationTableA,
						listTableAExcludeColumns,
						btnTableAInclude,
						btnTableAIncludeAll,
						null,
						false);
		btnTableAExcludeAll.addActionListener(mButtonTableAExcludeAllControlListActionListener);
		
		mButtonTableBIncludeAllControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableBExcludeColumns,
						btnTableBInclude,
						btnTableBIncludeAll,
						null,
						listTableBIncludeColumns,
						btnTableBExclude,
						btnTableBExcludeAll,
						comboBoxJoinOperationTableB,
						false);
		btnTableBIncludeAll.addActionListener(mButtonTableBIncludeAllControlListActionListener);
		
		mButtonTableBExcludeAllControlListActionListener = 
				new ButtonMoveControlListTableActionListener(
						listTableBIncludeColumns,
						btnTableBExclude,
						btnTableBExcludeAll,
						comboBoxJoinOperationTableB,
						listTableBExcludeColumns,
						btnTableBInclude,
						btnTableBIncludeAll,
						null,
						false);
		btnTableBExcludeAll.addActionListener(mButtonTableBExcludeAllControlListActionListener);
		

		// Stage 3
		
		
		
		// Pre-Stage 4 
		mListIncludeExcludeJoinTypeAddConstraintActionListener = 
				new ChoiceListJoinType(
						listTableAIncludeColumns, 
						listTableBIncludeColumns, 
						choiceJoinOperationJoinType);
		
		btnTableAInclude.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableAExclude.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableAIncludeAll.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableAExcludeAll.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableBInclude.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableBExclude.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableBIncludeAll.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		btnTableBExcludeAll.addActionListener(mListIncludeExcludeJoinTypeAddConstraintActionListener);
		
		// Stage 4
		Database.Join.Type[] joinTypes = Database.Join.Type.values();
		for(Database.Join.Type value : joinTypes) {
			String key = value.name().replace('_', ' ');
			JOIN_TO_SQL.put(key, value);
			choiceJoinOperationJoinType.addItem(key);
		}

		mComboBoxJoinOperationTableItemListener = 
				new ChoiceJoinOperationItemListener(comboBoxJoinOperationTableA, comboBoxJoinOperationTableB, btnJoinOperationAddConstraint, choiceJoinOperationJoinType);
		
		comboBoxJoinOperationTableA.addItemListener(mComboBoxJoinOperationTableItemListener);
		comboBoxJoinOperationTableB.addItemListener(mComboBoxJoinOperationTableItemListener);
		choiceJoinOperationJoinType.addItemListener(mComboBoxJoinOperationTableItemListener);
		
		btnJoinOperationAddConstraint.addActionListener(new ButtonAddConstraintActionListener());
		
		// Stage 5
		txtFieldNameTableNewTableName.addKeyListener(new TextFieldNewTableNameKeyListener());
		
		mButtonJoinTableActionListener = new ButtonJoinTableActionListener();
		btnJoinTable.addActionListener(mButtonJoinTableActionListener);

		tableJoinConstraints.getSelectionModel().addListSelectionListener(new ConstraintTableListSelectionListener());
		tableJoinConstraints.addContainerListener(new ConstraintTableContainerListener());
		btnJoinOperationRemoveSelected.addActionListener(new JoinOperationRemoveSelectActionListener());
		
		clearForm();
	}
	

}