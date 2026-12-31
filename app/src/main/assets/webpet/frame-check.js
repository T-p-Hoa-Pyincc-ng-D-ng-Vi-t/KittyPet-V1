(function (root) {
  'use strict';
  root.PetFrameCheck = function (rgba, width, height, viewport) {
    var count=0,minX=width,minY=height,maxX=-1,maxY=-1;
    for(var y=0;y<height;y++) for(var x=0;x<width;x++) {
      if(rgba[(y*width+x)*4+3]>32) {count++;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
    }
    var displayed = !viewport || (isFinite(viewport.width) && isFinite(viewport.height) && viewport.width>0 && viewport.height>0);
    if (viewport && typeof viewport.bottom === 'number') displayed = displayed && viewport.bottom>0 && viewport.right>0;
    return {visible:displayed && count>=100 && maxX-minX+1>=12 && maxY-minY+1>=16,pixels:count,width:maxX-minX+1,height:maxY-minY+1};
  };
})(window);
