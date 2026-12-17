/**
 * The Views shared by the local-music screens: SoundCloud-style menus and sheets, pickers, and drag and drop.
 *
 * <p>{@code LocalActivity} is the base of the invisible activities ({@code library.ImportActivity},
 * {@code library.BatchActivity}). {@code LocalSheet} builds a bottom sheet like SoundCloud's own menus and
 * {@code MenuRows} adds rows to the menus of a track and a playlist. {@code CappedScroll}, {@code PickerContent} and
 * {@code TickBox} are the dialog widgets. {@code DragReorder} rearranges rows of a SoundCloud list on a long press
 * (the orders are kept by {@code playlist.ManualOrder}); {@code TrackCellMarks} marks imported tracks in the track
 * cells of a playlist screen.
 */
package com.risound.extension.download.local.ui;
