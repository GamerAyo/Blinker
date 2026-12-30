package dev.layerblinker;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;

/**
 * Tap Ctrl while hovering a shulker box or ender chest to open a look-only view: hover items for
 * their tooltips, click a shulker box to go inside it, tap Ctrl again to go back to your inventory.
 */
public final class ChestView extends Screen {
	private final Screen parent;
	private final Deque<Shulker.Preview> path = new ArrayDeque<>();
	private boolean ctrlWas;
	private Button back;

	private ChestView(Screen parent, Shulker.Preview first) {
		super(Component.literal(first.title()));
		this.parent = parent;
		path.push(first);
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof AbstractContainerScreen<?> container)) return;
			// Ctrl must be pressed and let go on its own, so Ctrl+Q and Ctrl+click still work.
			Tap tap = new Tap();
			ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
				if (client.options.keyDrop.matches(event)) tap.spoiled = true;
				return true;
			});
			ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> {
				tap.spoiled = true;
				return true;
			});
			ScreenEvents.afterTick(screen).register(current -> {
				boolean down = client.hasControlDown();
				if (down && !tap.was) {
					tap.spoiled = false;
					tap.target = Shulker.hovered();
				}
				if (!down && tap.was && !tap.spoiled && tap.target != null && Config.current.ctrlPreview
						&& container.getMenu().getCarried().isEmpty()) {
					Shulker.forgetHovered();
					client.gui.setScreen(new ChestView(current, tap.target));
				}
				tap.was = down;
			});
		});
	}

	private static final class Tap {
		boolean was;
		boolean spoiled;
		Shulker.Preview target;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		back = addRenderableWidget(Button.builder(Component.literal("Back"), b -> goBack())
				.bounds(width / 2 - 82, bottom(), 80, 20).build());
		back.active = path.size() > 1;
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
				.bounds(width / 2 + 2, bottom(), 80, 20).build());
	}

	private static float scale() {
		return Config.current.previewScale / 100f;
	}

	private int left() {
		return width / 2 - Math.round((9 * 18 + 8) * scale() / 2);
	}

	private int top() {
		return Math.max(20, height / 2 - Math.round((Shulker.rows(path.peek().items()) * 18 + 8) * scale() / 2) - 10);
	}

	private int bottom() {
		return top() + Math.round((Shulker.rows(path.peek().items()) * 18 + 8) * scale()) + 6;
	}

	private void goBack() {
		if (path.size() > 1) path.pop();
		rebuildWidgets();
	}

	/** The item under the mouse, or an empty stack. */
	private ItemStack at(double x, double y) {
		List<ItemStack> items = path.peek().items();
		int column = (int) Math.floor(((x - left()) / scale() - 4) / 18);
		int row = (int) Math.floor(((y - top()) / scale() - 4) / 18);
		int index = row * 9 + column;
		return column < 0 || column > 8 || row < 0 || index >= items.size() ? ItemStack.EMPTY : items.get(index);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		ItemStack stack = at(event.x(), event.y());
		if (!stack.isEmpty() && Shulker.isContainer(stack) && path.size() < 3) {
			List<ItemStack> inside = Shulker.contents(stack);
			if (inside != null) {
				path.push(new Shulker.Preview(stack.getHoverName().getString(), inside));
				rebuildWidgets();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void tick() {
		boolean down = minecraft.hasControlDown();
		if (!down && ctrlWas) onClose();
		ctrlWas = down;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, path.peek().title(), width / 2, top() - 12, 0xFFFFFFFF);
		g.pose().pushMatrix();
		g.pose().translate(left(), top());
		g.pose().scale(scale(), scale());
		Shulker.panel(g, font, path.peek().items(), 0, 0);
		g.pose().popMatrix();
		g.centeredText(font, "Click a shulker box or bundle to open it. Tap Ctrl to close.", width / 2, bottom() + 26, 0xFFAAAAAA);
		ItemStack stack = at(mouseX, mouseY);
		if (!stack.isEmpty()) g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
	}
}
