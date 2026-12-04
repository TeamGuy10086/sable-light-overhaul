package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.MissileSmokePath;
import dev.sablelightoverhaul.MissileSmokePath.Node;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** Camera-independent work over snapshots of immutable trail nodes. */
final class MissileSmokePreparation {
    record Style(double width, double expansion, double lifetime, double lift, double seed) {}
    record Input(long id, List<Node> nodes, Style style) {}
    record Trail(List<Node> nodes, Style style, Map<Node, PreparedNode> geometry) {}
    record PreparedNode(Node before, Node after, Vec3 tangent, Vec3 driftPerTick, double widthVariation, double uv,
                        double tick, double radius, double nextRadius, double opacity, double nextOpacity) {
        boolean covers(double time) {
            return time >= tick && time <= tick + 1;
        }

        double radiusAt(double time) {
            return radius + (nextRadius - radius) * (time - tick);
        }

        double opacityAt(double time) {
            return opacity + (nextOpacity - opacity) * (time - tick);
        }
    }

    private MissileSmokePreparation() {}

    static Map<Long, Trail> prepare(List<Input> inputs, double tick) {
        Map<Long, Trail> result = new HashMap<>();
        for (Input input : inputs) {
            List<Node> nodes = input.nodes;
            Map<Node, PreparedNode> geometry = new IdentityHashMap<>(nodes.size());
            for (int i = 0; i < nodes.size(); i++) {
                Node node = nodes.get(i);
                Node before = i == 0 ? node : nodes.get(i - 1);
                Node after = i + 1 == nodes.size() ? node : nodes.get(i + 1);
                geometry.put(node, prepareNode(node, before, after, input.style, tick));
            }
            result.put(input.id, new Trail(nodes, input.style, geometry));
        }
        return result;
    }

    static PreparedNode prepareNode(Node node, Node before, Node after, Style style, double tick) {
        double phase = node.station() * .63 + style.seed;
        Vec3 drift = new Vec3(Math.sin(phase) * .10 / 20, style.lift / 20, Math.cos(phase * .79) * .10 / 20);
        double age = Math.max(0, tick - node.born());
        double nextAge = Math.max(0, tick + 1 - node.born());
        return new PreparedNode(before, after, tangent(node, before, after), drift,
            1 + .12 * Math.sin(phase) + .07 * Math.sin(phase * 2.71), node.station() * .17 + style.seed, tick,
            MissileSmokePath.radius(age, style.width, style.expansion),
            MissileSmokePath.radius(nextAge, style.width, style.expansion),
            MissileSmokePath.opacity(age, style.lifetime),
            MissileSmokePath.opacity(nextAge, style.lifetime));
    }

    static Vec3 tangent(Node node, Node before, Node after) {
        Vec3 from = before.strip() == node.strip() ? before.position() : node.position();
        Vec3 to = after.strip() == node.strip() ? after.position() : node.position();
        return to.subtract(from).normalize();
    }
}
