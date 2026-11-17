package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import java.awt.*;
import java.awt.geom.*;

/** Two matching fence arcs, with their fronts layered over actors; never paints unknown cells. */
final class FinaleEnclosure {
    private static void clipFloor(Graphics2D g,char[][] view,int size) {
        Area floor=new Area();
        for(int r=0;r<view.length;r++) for(int c=0;c<view[r].length;c++) {
            char k=TileType.kind(view[r][c]);
            if(k=='.'||k=='F') floor.add(new Area(new Rectangle2D.Double(c*size,r*size,size,size)));
        }
        g.clip(floor);
    }
    static void paint(Graphics2D graphics,char[][] view,int row,int col,int size,boolean front) {
        Graphics2D g=(Graphics2D)graphics.create();
        clipFloor(g,view,size);
        var image=FinaleAssets.FENCES;
        int split=image.getHeight()/2;
        double cx=(col+.5)*size,cy=(row+.8)*size;
        int left=(int)Math.round(cx-1.4*size),right=(int)Math.round(cx+1.4*size);
        int top=(int)Math.round(front ? cy+.02*size : cy-1.2*size);
        int bottom=(int)Math.round(top+(front ? .88 : .80)*size);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image,left,top,right,bottom,0,front?split:0,image.getWidth(),front?image.getHeight():split,null);
        g.dispose();
    }
    static void paintExit(Graphics2D graphics,char[][] view,int row,int col,int size) {
        Graphics2D g=(Graphics2D)graphics.create(); clipFloor(g,view,size);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        double cx=(col+.5)*size;
        double cy=(row+com.convergence.common.FinaleLayout.EXIT_CENTRE_Y)*size;
        double hw=com.convergence.common.FinaleLayout.EXIT_HALF_WIDTH*size;
        double hh=com.convergence.common.FinaleLayout.EXIT_HALF_HEIGHT*size;
        float pulse=(float)(.8+.2*Math.sin(System.nanoTime()/400_000_000.0));
        // A separate, shallow engraved dais; its glow stays clear of the question fence.
        Path2D platform=new Path2D.Double();
        double bevel=.07*size;
        platform.moveTo(cx-hw+bevel,cy-hh);platform.lineTo(cx+hw-bevel,cy-hh);
        platform.lineTo(cx+hw,cy-hh+bevel);platform.lineTo(cx+hw,cy+hh-bevel);
        platform.lineTo(cx+hw-bevel,cy+hh);platform.lineTo(cx-hw+bevel,cy+hh);
        platform.lineTo(cx-hw,cy+hh-bevel);platform.lineTo(cx-hw,cy-hh+bevel);platform.closePath();
        g.setPaint(new GradientPaint(0,(float)(cy-hh),new Color(255,226,137),
                0,(float)(cy+hh),new Color(139,89,24)));
        g.fill(platform);
        g.setStroke(new BasicStroke((float)(.018*size)));
        g.setColor(new Color(69,43,14));g.draw(platform);
        g.setStroke(new BasicStroke((float)(.008*size)));
        g.setColor(new Color(255,244,187,(int)(240*pulse)));
        g.draw(new RoundRectangle2D.Double(cx-hw+.045*size,cy-hh+.035*size,
                2*hw-.09*size,2*hh-.07*size,.04*size,.04*size));
        // Two matching compass marks show where the partners should stand.
        for(int side:new int[]{-1,1}) {
            double x=cx+side*.36*size,rx=.115*size,ry=.105*size;
            Path2D mark=new Path2D.Double();mark.moveTo(x,cy-ry);
            mark.lineTo(x+rx,cy);mark.lineTo(x,cy+ry);mark.lineTo(x-rx,cy);mark.closePath();
            g.setColor(new Color(91,58,20));g.fill(mark);
            g.setColor(new Color(255,239,163));g.draw(mark);
            g.draw(new Ellipse2D.Double(x-.035*size,cy-.035*size,.07*size,.07*size));
        }
        g.setColor(new Color(255,236,164));
        g.draw(new Line2D.Double(cx,cy-.13*size,cx,cy+.13*size));
        g.dispose();
    }
}
