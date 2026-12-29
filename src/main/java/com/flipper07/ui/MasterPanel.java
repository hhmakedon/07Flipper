/*
 * Copyright (c) 2020, Belieal <https://github.com/Belieal>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package com.flipper07.ui;

import com.flipper07.controller.FlippingPlugin;
import com.flipper07.ui.flipping.FlippingPanel;
import com.flipper07.ui.slots.SlotsPanel;
import com.flipper07.ui.statistics.StatsPanel;
import com.flipper07.jobs.WikiDataFetcherJob;
import com.flipper07.ui.uiutilities.CustomColors;
import com.flipper07.ui.uiutilities.FastTabGroup;
import net.runelite.client.ui.components.TitleCaseListCellRenderer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.flipper07.utilities.WikiDataSource;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Slf4j
public class MasterPanel extends PluginPanel
{
	@Getter
	private JComboBox<String> accountSelector;
	private FlippingPlugin plugin;
	private FastTabGroup tabGroup;
	private Timer liveStatusTimer;
	private JLabel liveStatusLabel;

	/**
	 * THe master panel is always present. The components added to it are components that should always be visible
	 * regardless of whether you are looking at the flipping panel or the statistics panel. The tab group to switch
	 * between the flipping and stats panel, the account selector dropdown menu, and the settings button are all examples
	 * of components that are always present, hence they are on the master panel.
	 *
	 * @param flippingPanel FlippingPanel represents the main tool of the plugin.
	 * @param statPanel     StatPanel represents useful performance statistics to the user.
	 */
	public MasterPanel(FlippingPlugin plugin,
					   FlippingPanel flippingPanel,
					   StatsPanel statPanel,
					   SlotsPanel slotsPanel)
	{
		super(false);

		this.plugin = plugin;

		setLayout(new BorderLayout());

		JPanel mainDisplay = new JPanel();

		accountSelector = accountSelector();
		tabGroup = tabSelector(mainDisplay, flippingPanel, statPanel, slotsPanel);

		JPanel header = createHeader(accountSelector, tabGroup);
		header.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0,0,4,0, ColorScheme.DARKER_GRAY_COLOR.darker()),
				BorderFactory.createEmptyBorder(0,0,5,0)));

		add(header, BorderLayout.NORTH);
		add(mainDisplay, BorderLayout.CENTER);
	}

	/**
	 * The header is at the top of the panel. It is the component that contains the account selector dropdown, the
	 * settings button to the right of the dropdown, and the tab selector which allows a user to select either the
	 * flipping or stats tab.
	 *
	 * @param accountSelector the account selector dropdown
	 * @param tabSelector     a tab group with allows a user to select either the flipping or stats tab to view.
	 * @return a jpanel representing the header.
	 */
	private JPanel createHeader(JComboBox accountSelector, MaterialTabGroup tabSelector)
	{
		JPanel accountSelectorPanel = new JPanel(new BorderLayout());
		accountSelectorPanel.setBackground(CustomColors.DARK_GRAY);
		accountSelectorPanel.add(accountSelector, BorderLayout.CENTER);
		accountSelectorPanel.setBorder(new EmptyBorder(0,0,4,0));

		JPanel header = new JPanel(new BorderLayout());
		header.setBackground(CustomColors.DARK_GRAY);
		header.add(accountSelectorPanel, BorderLayout.NORTH);
		header.add(createLiveStatusPanel(), BorderLayout.CENTER);
		header.add(tabSelector, BorderLayout.SOUTH);
		header.setBorder(new EmptyBorder(0,0,3,0));
		return header;
	}

	/**
	 * A one line status under the account selector showing how fresh the live prices are. Prices come from the
	 * OSRS Wiki real-time API (which is fed by RuneLite clients) and are refreshed every minute, so no server or
	 * account of our own is needed.
	 */
	private JPanel createLiveStatusPanel() {
		JPanel statusPanel = new JPanel(new BorderLayout());
		statusPanel.setBackground(CustomColors.DARK_GRAY);
		statusPanel.setBorder(new EmptyBorder(6, 4, 8, 4));

		liveStatusLabel = new JLabel("Live prices: starting...", SwingConstants.CENTER);
		liveStatusLabel.setFont(FontManager.getRunescapeSmallFont());
		liveStatusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		liveStatusLabel.setToolTipText("<html>Prices come from the OSRS Wiki real-time API, which is built from<br>" +
			"RuneLite players' Grand Exchange trades. 07Flipper refreshes them<br>" +
			"every minute. No account, login or server is needed.</html>");
		statusPanel.add(liveStatusLabel, BorderLayout.CENTER);

		liveStatusTimer = new Timer(1000, e -> updateLiveStatus());
		liveStatusTimer.start();
		return statusPanel;
	}

	private void updateLiveStatus() {
		Instant lastUpdate = plugin.getTimeOfLastWikiRequest();
		WikiDataSource source = plugin.getCurrentWikiDataSource();
		String market = source == WikiDataSource.HARDCORE ? " (HC)" : source == WikiDataSource.DMM ? " (DMM)" : "";
		if (lastUpdate == null) {
			liveStatusLabel.setText("Live prices" + market + ": waiting for first update");
			liveStatusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			return;
		}
		long secondsAgo = Math.max(0, Duration.between(lastUpdate, Instant.now()).getSeconds());
		//a little grace on top of the interval before calling the prices stale, since a request takes time
		boolean fresh = secondsAgo <= WikiDataFetcherJob.requestInterval + 30;
		liveStatusLabel.setText((fresh ? "\u25CF Live prices" : "\u25CB Prices") + market + " \u00B7 updated " + formatAgo(secondsAgo));
		liveStatusLabel.setForeground(fresh ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.PROGRESS_INPROGRESS_COLOR);
	}

	private static String formatAgo(long seconds) {
		if (seconds < 60) {
			return seconds + "s ago";
		}
		if (seconds < 3600) {
			return (seconds / 60) + "m ago";
		}
		return (seconds / 3600) + "h ago";
	}

	/**
	 * This is the dropdown at the top of the header which allows the user to select which account they want to view.
	 * Its only set to visible if the user has more than once account with a trading history.
	 *
	 * @return the account selector.
	 */
	private JComboBox accountSelector()
	{
		JComboBox viewSelectorDropdown = new JComboBox();
		//keep it hidden until setupAccSelectorDropdown populates it. An empty combo box has a null selection,
		//which the title case renderer can't render, so painting the panel while it is empty crashes the client.
		viewSelectorDropdown.setVisible(false);
		viewSelectorDropdown.setBackground(CustomColors.DARK_GRAY_LIGHTER);
		viewSelectorDropdown.getAccessibleContext().setAccessibleName("Account");
		viewSelectorDropdown.setForeground(ColorScheme.GRAND_EXCHANGE_PRICE);
		//TitleCaseListCellRenderer calls value.toString() and so throws on a null selection
		TitleCaseListCellRenderer titleCaseRenderer = new TitleCaseListCellRenderer();
		viewSelectorDropdown.setRenderer((list, value, index, isSelected, cellHasFocus) ->
			titleCaseRenderer.getListCellRendererComponent(list, value == null ? "" : value, index, isSelected, cellHasFocus));

		viewSelectorDropdown.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1,1,1,1, ColorScheme.DARKER_GRAY_COLOR.darker()),
			BorderFactory.createEmptyBorder(4,2,4,2)));
		viewSelectorDropdown.setToolTipText("Select which of your account's trades list you want to view");
		viewSelectorDropdown.addItemListener(event ->
		{
			if (event.getStateChange() == ItemEvent.SELECTED)
			{
				String selectedName = (String) event.getItem();
				plugin.changeView(selectedName);
			}
		});

		return viewSelectorDropdown;
	}

	/**
	 * Adds the tabs for the flipping panel and stats panel onto the main display panel. These tabs can then
	 * be clicked to view the flipping/stats panel
	 *
	 * @param mainDisplay   the panel on which the tabs will be put and on which either the flipping or stats panel will be
	 *                      rendered
	 * @return
	 */
	private FastTabGroup tabSelector(JPanel mainDisplay, JPanel flippingPanel, JPanel statPanel, JPanel slotsPanel)
	{
		FastTabGroup tabGroup = new FastTabGroup(mainDisplay);
		MaterialTab flippingTab = new MaterialTab("flipping", tabGroup, flippingPanel);
		MaterialTab statisticsTab = new MaterialTab("stats", tabGroup, statPanel);
		MaterialTab slotsTab = new MaterialTab("slots", tabGroup, slotsPanel);

		tabGroup.addTab(slotsTab);
		tabGroup.addTab(flippingTab);
		tabGroup.addTab(statisticsTab);

		tabGroup.select(flippingTab);
		return tabGroup;
	}

	public Set<String> getViewSelectorItems()
	{
		Set<String> items = new HashSet<>();
		for (int i = 0; i < accountSelector.getItemCount(); i++)
		{
			items.add(accountSelector.getItemAt(i));
		}
		return items;
	}

	public void addView(JPanel panel, String name) {
		tabGroup.addView(panel, name);
	}

	public void showView(String name) {
		tabGroup.showView(name);
	}

	public void selectPreviouslySelectedTab() {
		tabGroup.selectPreviouslySelectedTab();
	}

	/**
	 * There are certain views that should not be viewable unless the user is logged in because they require the
	 * currently logged in account. This method is used to revert back to a "safe" previously selected tab that is
	 * safe to view when an account is logged out.
	 */
	public void revertToSafeDisplay() {
		tabGroup.revertToSafeDisplay();
	}

	/**
	 * sets up the account selector dropdown that lets you change which account's trade list you
	 * are looking at.
	 */
	public void setupAccSelectorDropdown(Set<String> currentAccounts) {
		//this is invoked on the game client thread during startup, but it mutates the account
		//selector (a swing combo box whose listener rebuilds the panels), so bounce to the edt
		if (!SwingUtilities.isEventDispatchThread()) {
			SwingUtilities.invokeLater(() -> setupAccSelectorDropdown(currentAccounts));
			return;
		}

		//the selector is set up again when switching between the regular and hardcore trade histories
		accountSelector.removeAllItems();

		//adding an item causes the event listener (changeView) to fire which causes stat panel
		//and flipping panel to rebuildItemsDisplay. I think this only happens on the first item you add.
		accountSelector.addItem(FlippingPlugin.ACCOUNT_WIDE);

		currentAccounts.forEach(displayName -> accountSelector.addItem(displayName));

		//sets the account selector dropdown to visible or not depending on whether the config option has been
		//selected and there are > 1 accounts.
		if (currentAccounts.size() > 1) {
			accountSelector.setVisible(true);
		} else {
			accountSelector.setVisible(false);
		}
	}

	/**
	* Stops the live status timer on shutdown.
	*/
	public void dispose() {
		if (liveStatusTimer != null) {
			liveStatusTimer.stop();
		}
	}
}
