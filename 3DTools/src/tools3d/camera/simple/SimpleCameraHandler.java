package tools3d.camera.simple;

import org.jogamp.java3d.BoundingSphere;
import org.jogamp.java3d.Bounds;
import org.jogamp.java3d.BranchGroup;
import org.jogamp.java3d.Canvas3D;
import org.jogamp.java3d.CapabilityNotSetException;
import org.jogamp.java3d.PickInfo;
import org.jogamp.java3d.Transform3D;
import org.jogamp.java3d.TransformGroup;
import org.jogamp.java3d.utils.behaviors.mouse.MouseBehaviorCallback;
import org.jogamp.java3d.utils.behaviors.mouse.MouseRotate;
import org.jogamp.java3d.utils.behaviors.vp.OrbitBehavior;
import org.jogamp.java3d.utils.pickfast.PickCanvas;
import org.jogamp.java3d.utils.universe.ViewingPlatform;
import org.jogamp.vecmath.Point3d;
import org.jogamp.vecmath.Quat4d;
import org.jogamp.vecmath.Tuple3d;
import org.jogamp.vecmath.Vector3d;

import com.jogamp.newt.event.KeyAdapter;
import com.jogamp.newt.event.KeyEvent;
import com.jogamp.newt.event.MouseAdapter;
import com.jogamp.newt.event.MouseEvent;

import tools3d.utils.YawPitch;

public class SimpleCameraHandler extends BranchGroup {
	private final ViewingPlatform	viewingPlatform;

	private final Canvas3D			canvas3D;

	private MyMouseRotater			freeLookMouseRotate;

	private MouseRotate				modelRotateMouseRotate;

	private MouseRotate				worldRotateMouseRotate;

	private OrbitBehavior			orbitMouseRotate;	

	private PickCanvas				selectPickCanvas;

	private double					defaultMove	= 1d;

	private enum ROTATE_MODE {
		WORLD, MODEL, CAMERA, ORBIT
	};

	private final ROTATE_MODE	defaultMode			= ROTATE_MODE.ORBIT;
	private ROTATE_MODE	mode			= defaultMode;

	private boolean		topHalfOnly		= true;

	private Transform3D	viewTransform	= new Transform3D();

	private YawPitch	yawPitch		= new YawPitch();

	private Vector3d	loc				= new Vector3d();
	
	// hold onto the orbit bounds and other transforms to reset each time ORBIT selected
	private Bounds					orbitBounds;
	private Transform3D	worldInitialTransform	= new Transform3D();
	private Transform3D	modelInialTransform	= new Transform3D();
	

	public SimpleCameraHandler(	ViewingPlatform viewingPlatform, Canvas3D canvas3D, BranchGroup modelGroup,
								TransformGroup worldRotateTransformGroup, TransformGroup modelRotateTransformGroup,
								boolean defaultToFreeLook, double defaultMove) {
		this(viewingPlatform, canvas3D, modelGroup, worldRotateTransformGroup, modelRotateTransformGroup,
				defaultToFreeLook);
		this.defaultMove = defaultMove;

	}

	public SimpleCameraHandler(	ViewingPlatform _viewingPlatform, Canvas3D _canvas3D, BranchGroup modelGroup,
								TransformGroup worldRotateTransformGroup, TransformGroup modelRotateTransformGroup,
								boolean defaultToFreeLook) {
		this(_viewingPlatform, _canvas3D, modelGroup, worldRotateTransformGroup, modelRotateTransformGroup,
				defaultToFreeLook, false);
	}

	public SimpleCameraHandler(	ViewingPlatform _viewingPlatform, Canvas3D _canvas3D, BranchGroup modelGroup,
								TransformGroup worldRotateTransformGroup, TransformGroup modelRotateTransformGroup,
								boolean defaultToFreeLook, boolean _topHalfOnly) {
		System.out.println("SimpleCameraHandler right mouse to change from model spin to freelook");
		this.viewingPlatform = _viewingPlatform;
		this.canvas3D = _canvas3D;
		this.topHalfOnly = _topHalfOnly;
		
		
		worldRotateTransformGroup.getTransform(worldInitialTransform);
		worldRotateTransformGroup.getTransform(modelInialTransform);

		//NifSkope allow roations toward camera and around Y, I can't reproduce 
		// instead I'll allow 1 axis per event to decrease smooshing
		orbitMouseRotate = new OrbitBehavior(canvas3D) {
			int lastX = 0;
			int lastY = 0;
			@Override
			protected void processMouseEvent(MouseEvent evt) {
				if (evt.getEventType() == MouseEvent.EVENT_MOUSE_DRAGGED) {
					double xFact = this.getRotXFactor();
					double yFact = this.getRotYFactor();
					
					int x = evt.getX()- lastX;
					int y = evt.getY()- lastY;
					//Notice no setters but the array can be got
					if (Math.abs(x) >= Math.abs(y))
						this.setRotYFactor(0);
					else
						this.setRotXFactor(0);

					super.processMouseEvent(evt);

					//set it back cos the same event is reused
					this.setRotXFactor(xFact);
					this.setRotYFactor(yFact);
					
					lastX = evt.getX();
					lastY = evt.getY();
						
				} else {
					super.processMouseEvent(evt);
				}
			}
		};
		orbitMouseRotate.setSchedulingBounds(new BoundingSphere(new Point3d(0.0, 0.0, 0.0), Double.POSITIVE_INFINITY));
		orbitMouseRotate.setEnable(false);		
		orbitMouseRotate.setViewingPlatform(viewingPlatform); //extra call
		addChild(orbitMouseRotate);

		worldRotateTransformGroup.setCapability(TransformGroup.ALLOW_TRANSFORM_READ);
		worldRotateTransformGroup.setCapability(TransformGroup.ALLOW_TRANSFORM_WRITE);
		worldRotateMouseRotate = new MouseRotate(canvas3D, worldRotateTransformGroup) {
			@Override
			protected void doProcess(MouseEvent evt) {
				processMouseEvent(evt);
				if (!topHalfOnly || evt.getY() < canvas3D.getGLWindow().getHeight() / 2)
					super.doProcess(evt);
			}
		};
		worldRotateMouseRotate
				.setSchedulingBounds(new BoundingSphere(new Point3d(0.0, 0.0, 0.0), Double.POSITIVE_INFINITY));
		worldRotateMouseRotate.setEnable(false);
		addChild(worldRotateMouseRotate);

		modelRotateTransformGroup.setCapability(TransformGroup.ALLOW_TRANSFORM_READ);
		modelRotateTransformGroup.setCapability(TransformGroup.ALLOW_TRANSFORM_WRITE);
		modelRotateMouseRotate = new MouseRotate(canvas3D, modelRotateTransformGroup) {
			@Override
			protected void doProcess(MouseEvent evt) {
				processMouseEvent(evt);
				if (!topHalfOnly || evt.getY() < canvas3D.getGLWindow().getHeight() / 2)
					super.doProcess(evt);
			}
		};
		modelRotateMouseRotate
				.setSchedulingBounds(new BoundingSphere(new Point3d(0.0, 0.0, 0.0), Double.POSITIVE_INFINITY));
		modelRotateMouseRotate.setEnable(false);
		addChild(modelRotateMouseRotate);

		freeLookMouseRotate = new MyMouseRotater(canvas3D, viewingPlatform.getViewPlatformTransform());

		freeLookMouseRotate
				.setSchedulingBounds(new BoundingSphere(new Point3d(0.0, 0.0, 0.0), Double.POSITIVE_INFINITY));
		freeLookMouseRotate.setEnable(true);
		addChild(freeLookMouseRotate);

		freeLookMouseRotate.setupCallback(new MouseBehaviorCallback() {
			@Override
			public void transformChanged(int type, Transform3D transform) {
				// ensure yaw pitch only				
				viewingPlatform.getViewPlatformTransform().getTransform(viewTransform);
				yawPitch.set(viewTransform);
				viewTransform.setRotation(yawPitch.get(new Quat4d()));
				viewingPlatform.getViewPlatformTransform().setTransform(viewTransform);
				//canvas3D.getGLWindow().setTitle("Rot = " + yawPitch + " Loc = " + loc);
			}
		});

		

		selectPickCanvas = new PickCanvas(canvas3D, modelGroup);
		selectPickCanvas.setMode(PickInfo.PICK_GEOMETRY);
		selectPickCanvas.setTolerance(0.0f);
		selectPickCanvas.setFlags(PickInfo.CLOSEST_INTERSECTION_POINT);

		canvas3D.getGLWindow().addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getButton() == MouseEvent.BUTTON1) {
					centerOnPickedObject(e);
				} else if (e.getButton() == MouseEvent.BUTTON3) {
					cycleMode();
				}

			}

			@Override
			public void mouseWheelMoved(MouseEvent e) {
				//ORBIT has it's own mouse wheel
				if (mode == ROTATE_MODE.ORBIT) {
					viewingPlatform.getViewPlatformTransform().getTransform(viewTransform);

					double moveAmount = defaultMove;
					if (e.isShiftDown()) {
						moveAmount = defaultMove * 0.1;
					}

					Vector3d forward = new Vector3d(0, 0, -1);
					Vector3d m = new Vector3d(0, 0, 0);
					if (e.getRotation()[1] < 0) {
						m.set(forward);
					} else {
						m.set(forward);
						m.negate();
					}
					m.scale(moveAmount);

					viewTransform.get(loc);
					loc.add(m);
					viewTransform.setTranslation(loc);

					viewingPlatform.getViewPlatformTransform().setTransform(viewTransform);

					//canvas3D.getGLWindow().setTitle("Rot = " + yawPitch + " Loc = " + loc);
				}
			}
		});

		System.out.println("Mouse wheel zoom in/out");

		canvas3D.getGLWindow().addKeyListener(new KeyAdapter() {

			@Override
			public void keyPressed(KeyEvent e) {
				viewingPlatform.getViewPlatformTransform().getTransform(viewTransform);

				double moveAmount = defaultMove;
				if (e.isShiftDown()) {
					moveAmount = defaultMove * 0.1;
				}

				Vector3d forward = new Vector3d(0, 0, -1);
				Vector3d left = new Vector3d(-1, 0, 0);
				Vector3d up = new Vector3d(0, 1, 0);
				Vector3d m = new Vector3d(0, 0, 0);

				if (e.getKeyCode() == KeyEvent.VK_W) {
					m.set(forward);
				} else if (e.getKeyCode() == KeyEvent.VK_S) {
					m.set(forward);
					m.negate();
				} else if (e.getKeyCode() == KeyEvent.VK_Q) {
					m.set(up);
				} else if (e.getKeyCode() == KeyEvent.VK_Z) {
					m.set(up);
					m.negate();
				} else if (e.getKeyCode() == KeyEvent.VK_A) {
					m.set(left);
				} else if (e.getKeyCode() == KeyEvent.VK_D) {
					m.set(left);
					m.negate();
				} else {
					m.set(0, 0, 0);
				}

				m.scale(moveAmount);

				viewTransform.get(loc);
				loc.add(m);
				viewTransform.setTranslation(loc);

				viewingPlatform.getViewPlatformTransform().setTransform(viewTransform);

				//canvas3D.getGLWindow().setTitle("Rot = " + yawPitch + " loc = " + loc);
			}

		});

		System.out.println("W S A D Q Z move Camera");
		configMode(defaultToFreeLook ? ROTATE_MODE.CAMERA : defaultMode);//set to the default mode
	}

	private void cycleMode() {
		if (mode == ROTATE_MODE.WORLD) {
			configMode(ROTATE_MODE.MODEL);
		} else if (mode == ROTATE_MODE.MODEL) {
			configMode(ROTATE_MODE.CAMERA);
		} else if (mode == ROTATE_MODE.CAMERA) {
			configMode(ROTATE_MODE.ORBIT);
		} else {
			configMode(ROTATE_MODE.WORLD);
		}
	}

	private void configMode(ROTATE_MODE newMode) {
		mode = newMode;
		if (mode == ROTATE_MODE.WORLD) {
			freeLookMouseRotate.setEnable(false);
			modelRotateMouseRotate.setEnable(false);
			worldRotateMouseRotate.setEnable(true);
			orbitMouseRotate.setEnable(false);
		} else if (mode == ROTATE_MODE.MODEL) {
			freeLookMouseRotate.setEnable(false);
			modelRotateMouseRotate.setEnable(true);
			worldRotateMouseRotate.setEnable(false);
			orbitMouseRotate.setEnable(false);
		} else if (mode == ROTATE_MODE.CAMERA) {
			freeLookMouseRotate.setEnable(true);
			modelRotateMouseRotate.setEnable(false);
			worldRotateMouseRotate.setEnable(false);
			orbitMouseRotate.setEnable(false);
		} else if (mode == ROTATE_MODE.ORBIT) {
			freeLookMouseRotate.setEnable(false);
			modelRotateMouseRotate.setEnable(false);
			worldRotateMouseRotate.setEnable(false);
			orbitMouseRotate.setEnable(true);
			//reset to the orbit bounds, after a delay on this mode
			Thread t = new Thread(new Runnable() {
				@Override
				public void run() {
					try {
						Thread.sleep(1000);
					} catch (InterruptedException e) {
						e.printStackTrace();
					}
					// are we still on ORBIT? if so reset the whole thing
					if (mode == ROTATE_MODE.ORBIT && orbitBounds != null) {
						viewBounds(orbitBounds);
						worldRotateMouseRotate.getTransformGroup().setTransform(worldInitialTransform);
						modelRotateMouseRotate.getTransformGroup().setTransform(modelInialTransform);
					}
				}
			});
			t.start();		
		} else {
			System.err.println("bad mode " + mode);
			return;
		}

		System.out.println("Mode set to " + mode.name());

	}

	protected void centerOnPickedObject(MouseEvent mouseEvent) {
		if (mouseEvent != null) {
			selectPickCanvas.setShapeLocation(mouseEvent);
		}

		PickInfo result = null;
		try {
			result = selectPickCanvas.pickClosest();
		} catch (CapabilityNotSetException e) {
			System.out.println(e.toString());
		} catch (ArrayIndexOutOfBoundsException e) {
			e.printStackTrace();
		} catch (NullPointerException e) {
			//extremely common, bug in Java3D
			/* java.lang.NullPointerException
			at org.jogamp.java3d.IndexedTriangleStripArrayRetained.intersect(IndexedTriangleStripArrayRetained.java:67)
			at org.jogamp.java3d.Shape3DRetained.intersect(Shape3DRetained.java:684)
			at org.jogamp.java3d.PickInfo.pick(PickInfo.java:889)
			at org.jogamp.java3d.BranchGroupRetained.pickAllSorted(BranchGroupRetained.java:304)
			at org.jogamp.java3d.BranchGroupRetained.pickClosest(BranchGroupRetained.java:337)
			at org.jogamp.java3d.BranchGroup.pickClosest(BranchGroup.java:457)
			at org.jogamp.java3d.utils.pickfast.PickTool.pickClosest(PickTool.java:444)*/
		}

		if (result != null) {
			Point3d eye = new Point3d(0, 0, 0);
			Point3d center = new Point3d(0, 0, 0);

			Point3d intPoint = new Point3d();
			result.getClosestIntersectionPoint().get(intPoint);
			intPoint.get(center);
			intPoint.get(eye);
			//eye.z += 5;
			setView(eye, center);
		}

	}

	public void setView(Point3d eye, Point3d center) {
		Transform3D t = new Transform3D();
		Vector3d up = new Vector3d(0, 1, 0);
		if (eye.x == center.x && eye.y == center.y) {
			center.y += 0.01;
			center.x += 0.01;
			center.z -= 0.01;
		}

		t.lookAt(eye, center, up);
		t.invert();
		viewTransform.set(t);
		viewingPlatform.getViewPlatformTransform().setTransform(viewTransform);
		orbitMouseRotate.setRotationCenter(center);//also orbit that point
		
		//System.out.println("setView eye=" + dp2(eye) + ", center=" + dp2(center) + ", up=" + dp2(up));
		 
	}

	public void viewBounds(Bounds bounds) {
		if (bounds instanceof BoundingSphere) {
			orbitBounds = new BoundingSphere(bounds);
			Point3d eye = new Point3d(0, 0, 0);
			Point3d center = new Point3d(0, 0, 0);
			BoundingSphere boundingSphere = (BoundingSphere)bounds;
			boundingSphere.getCenter(center);
			// set eye to the same as center, before just taking z back by diameter
			eye.set(center);

			// some time radius is -1 or a massive number, ignore those
			if (boundingSphere.getRadius() < 50000 && boundingSphere.getRadius() > 0) {
				eye.z += boundingSphere.getRadius() * 2d;
			} else {
				eye.z += 5;
				System.out.println("boundingSphere.getRadius() " + boundingSphere.getRadius());
			}

			setView(eye, center);
		} else {
			System.out.println("bounds not handled " + bounds);
		}
	}

	public static String dp2(Tuple3d in) {
		return "(" + twoDecimals(in.x) + "," + twoDecimals(in.y) + "," + twoDecimals(in.z) + ")";
	}

	private static double twoDecimals(double numberToTrim) {
		boolean addOne = ((numberToTrim * 100.0 - (int)(numberToTrim * 100.0)) >= 0.5);
		double output = ((int)(numberToTrim * 100)) / 100.0;
		if (addOne) {
			output += 0.1;
		}
		return output;
	}

}
